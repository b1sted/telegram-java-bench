#!/usr/bin/env bash
#
# Generates a local certificate authority, a server certificate for
# 127.0.0.1/localhost and a PKCS#12 truststore for clients.
#
# Usage:
#   scripts/gen-certs.sh [output-dir]
#
# The default output directory is bench-prod/certs. Generated private keys and
# stores are intentionally ignored by git.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CERT_DIR="${1:-${SCRIPT_DIR}/../certs}"
STORE_PASS="${CERT_STORE_PASS:-changeit}"
DAYS="${CERT_DAYS:-3650}"

mkdir -p "${CERT_DIR}"

# ---------------------------------------------------------------------------
# Local certificate authority
# ---------------------------------------------------------------------------

if [[ ! -f "${CERT_DIR}/ca.key" || ! -f "${CERT_DIR}/ca.crt" ]]; then
    echo "==> generating local CA"

    openssl genrsa -out "${CERT_DIR}/ca.key" 4096

    openssl req \
        -x509 \
        -new \
        -nodes \
        -key "${CERT_DIR}/ca.key" \
        -sha256 \
        -days "${DAYS}" \
        -subj "/CN=telegram-java-bench-prod-local-ca" \
        -out "${CERT_DIR}/ca.crt"
else
    echo "==> reusing existing local CA"
fi

# ---------------------------------------------------------------------------
# Server certificate for 127.0.0.1 and localhost
# ---------------------------------------------------------------------------

echo "==> generating server certificate"

openssl genrsa -out "${CERT_DIR}/server.key" 2048

cat > "${CERT_DIR}/server.ext" <<'EOF'
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = IP:127.0.0.1, IP:10.200.1.2, DNS:localhost
EOF

openssl req \
    -new \
    -key "${CERT_DIR}/server.key" \
    -subj "/CN=localhost" \
    -out "${CERT_DIR}/server.csr"

openssl x509 \
    -req \
    -in "${CERT_DIR}/server.csr" \
    -CA "${CERT_DIR}/ca.crt" \
    -CAkey "${CERT_DIR}/ca.key" \
    -CAcreateserial \
    -days "${DAYS}" \
    -sha256 \
    -extfile "${CERT_DIR}/server.ext" \
    -out "${CERT_DIR}/server.crt"

# Netty accepts an unencrypted PKCS#8 private key PEM.
openssl pkcs8 \
    -topk8 \
    -nocrypt \
    -in "${CERT_DIR}/server.key" \
    -out "${CERT_DIR}/server-pkcs8.key"

mv "${CERT_DIR}/server-pkcs8.key" "${CERT_DIR}/server.key"

# ---------------------------------------------------------------------------
# Client truststore
# ---------------------------------------------------------------------------

echo "==> generating client truststore"

rm -f "${CERT_DIR}/truststore.p12"

keytool \
    -importcert \
    -noprompt \
    -alias telegram-java-bench-prod-local-ca \
    -file "${CERT_DIR}/ca.crt" \
    -keystore "${CERT_DIR}/truststore.p12" \
    -storetype PKCS12 \
    -storepass "${STORE_PASS}"

# ---------------------------------------------------------------------------
# Summary
# ---------------------------------------------------------------------------

echo "==> certificates written to ${CERT_DIR}"
ls -1 "${CERT_DIR}"
