#!/usr/bin/env bash
#
# Isolated Linux network namespace for prod-mock with veth + tc netem.
#
# The mock runs inside the "tgbench-mock" namespace and is reachable from the
# root namespace at 10.200.1.2 (the runner's mock_host). The host side of the
# veth pair is 10.200.1.1. Both egress directions get half of the configured
# delay/jitter/loss, so the end-to-end round trip is approximately the value
# passed on the command line.
#
# Usage:
#   scripts/netem-ns.sh up [--delay-ms 15] [--jitter-ms 3] [--loss-pct 0.5]
#   scripts/netem-ns.sh down
#   scripts/netem-ns.sh status
#
# Requires root (or CAP_NET_ADMIN) because it creates namespaces, veth links
# and tc qdiscs.

set -euo pipefail

NETNS="${NETEM_NETNS:-tgbench-mock}"
HOST_IF="${NETEM_HOST_IF:-veth-bot}"
MOCK_IF="${NETEM_MOCK_IF:-veth-mock}"
HOST_ADDR="${NETEM_HOST_ADDR:-10.200.1.1/24}"
MOCK_ADDR="${NETEM_MOCK_ADDR:-10.200.1.2/24}"
MOCK_HOST="${NETEM_MOCK_HOST:-10.200.1.2}"

DELAY_MS="15"
JITTER_MS="3"
LOSS_PCT="0.5"

usage() {
    cat <<EOF
Usage: $(basename "$0") <command> [options]

Commands:
  up [--delay-ms N] [--jitter-ms N] [--loss-pct N]
        (Re)create netns "${NETNS}" and the veth pair
        ${HOST_IF} (${HOST_ADDR}) <-> ${MOCK_IF} (${MOCK_ADDR}).
        Configure tc netem on both legs.

  down  Remove the namespace and the host-side veth link (idempotent).

  status
        Show ip netns, interface addresses and tc qdiscs for both legs.

Current defaults: delay=${DELAY_MS}ms jitter=${JITTER_MS}ms loss=${LOSS_PCT}%
EOF
}

require_root() {
    if [[ "${EUID}" -ne 0 ]]; then
        echo "error: $(basename "$0") requires root (CAP_NET_ADMIN)" >&2
        exit 1
    fi
}

# Print <value>/2 with up to three decimals (awk keeps the script portable).
half() {
    awk -v v="$1" 'BEGIN { printf "%.3f", v / 2 }'
}

# netem accepts e.g. "7.5ms" and "0.25%"; strip a trailing ".000".
trim_number() {
    local value="$1"
    value="${value%.000}"
    printf '%s' "${value}"
}

netem_args() {
    local delay_half jitter_half loss_half
    delay_half="$(trim_number "$(half "${DELAY_MS}")")"
    jitter_half="$(trim_number "$(half "${JITTER_MS}")")"
    loss_half="$(trim_number "$(half "${LOSS_PCT}")")"

    local args=("delay" "${delay_half}ms")
    if awk -v j="${jitter_half}" 'BEGIN { exit !(j > 0) }'; then
        args+=("${jitter_half}ms" "distribution" "normal")
    fi
    if awk -v l="${loss_half}" 'BEGIN { exit !(l > 0) }'; then
        args+=("loss" "${loss_half}%")
    fi
    printf '%s\n' "${args[@]}"
}

delete_if_present() {
    # Remove namespace/links without failing when they are already gone.
    ip netns del "${NETNS}" 2>/dev/null || true
    ip link del "${HOST_IF}" 2>/dev/null || true
}

cmd_up() {
    require_root
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --delay-ms)  DELAY_MS="${2:?--delay-ms needs a value}";  shift 2 ;;
            --jitter-ms) JITTER_MS="${2:?--jitter-ms needs a value}"; shift 2 ;;
            --loss-pct)  LOSS_PCT="${2:?--loss-pct needs a value}";  shift 2 ;;
            -h|--help)   usage; exit 0 ;;
            *) echo "error: unknown option for up: $1" >&2; usage >&2; exit 2 ;;
        esac
    done

    echo "==> recreating netns ${NETNS} and veth pair ${HOST_IF} <-> ${MOCK_IF}"
    delete_if_present

    ip netns add "${NETNS}"
    ip link add "${HOST_IF}" type veth peer name "${MOCK_IF}"
    ip link set "${MOCK_IF}" netns "${NETNS}"

    ip addr add "${HOST_ADDR}" dev "${HOST_IF}"
    ip link set "${HOST_IF}" up

    ip -n "${NETNS}" addr add "${MOCK_ADDR}" dev "${MOCK_IF}"
    ip -n "${NETNS}" link set "${MOCK_IF}" up
    ip -n "${NETNS}" link set lo up

    mapfile -t NETEM < <(netem_args)
    tc qdisc replace dev "${HOST_IF}" root netem "${NETEM[@]}"
    ip netns exec "${NETNS}" tc qdisc replace dev "${MOCK_IF}" root netem "${NETEM[@]}"

    local delay_half jitter_half loss_half effective_loss
    delay_half="$(trim_number "$(half "${DELAY_MS}")")"
    jitter_half="$(trim_number "$(half "${JITTER_MS}")")"
    loss_half="$(trim_number "$(half "${LOSS_PCT}")")"
    # End-to-end loss for two independent halves: 1 - (1 - p/2)^2.
    effective_loss="$(awk -v l="${LOSS_PCT}" 'BEGIN {
        p = l / 100.0
        printf "%.3f", (1 - (1 - p / 2) ^ 2) * 100
    }')"

    echo
    echo "netns ready: ${NETNS}"
    echo "  mock address : ${MOCK_HOST} (${MOCK_ADDR})"
    echo "  host address : ${HOST_ADDR%/*} (${HOST_IF})"
    echo "  per leg      : delay=${delay_half}ms jitter=${jitter_half}ms loss=${loss_half}%"
    echo "  end-to-end   : ~${DELAY_MS}ms RTT (+/- ${JITTER_MS}ms jitter), ~${effective_loss}% loss"
    echo
    echo "hint: run prod-mock with --host=${MOCK_HOST} inside 'ip netns exec ${NETNS}'"
}

cmd_down() {
    require_root
    echo "==> removing netns ${NETNS} and link ${HOST_IF} (if present)"
    delete_if_present
    echo "down: done"
}

cmd_status() {
    echo "==> ip netns"
    ip netns list || true

    echo
    echo "==> ${HOST_IF} (root ns)"
    if ip link show "${HOST_IF}" >/dev/null 2>&1; then
        ip addr show dev "${HOST_IF}"
        echo "-- tc qdisc ${HOST_IF}"
        tc qdisc show dev "${HOST_IF}"
    else
        echo "${HOST_IF} not present"
    fi

    echo
    echo "==> ${MOCK_IF} (netns ${NETNS})"
    if ip netns list | awk '{print $1}' | grep -qx "${NETNS}"; then
        ip -n "${NETNS}" addr show dev "${MOCK_IF}"
        echo "-- tc qdisc ${MOCK_IF}"
        ip netns exec "${NETNS}" tc qdisc show dev "${MOCK_IF}"
    else
        echo "netns ${NETNS} not present"
    fi
}

main() {
    local command="${1:-}"
    if [[ -z "${command}" ]]; then
        usage >&2
        exit 2
    fi
    shift

    case "${command}" in
        up)     cmd_up "$@" ;;
        down)   cmd_down "$@" ;;
        status) cmd_status "$@" ;;
        -h|--help|help) usage ;;
        *) echo "error: unknown command: ${command}" >&2; usage >&2; exit 2 ;;
    esac
}

main "$@"
