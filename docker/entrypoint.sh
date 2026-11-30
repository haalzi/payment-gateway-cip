#!/bin/sh
set -e

KEY_DIR=/app/keys

if [ -z "$JWT_PRIVATE_KEY" ] || [ -z "$JWT_PUBLIC_KEY" ]; then
    if [ ! -f "$KEY_DIR/jwt-private.pem" ] || [ ! -f "$KEY_DIR/jwt-public.pem" ]; then
        echo "JWT keys not provided, generating a development keypair in $KEY_DIR"
        openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
            -out "$KEY_DIR/jwt-private.pem" 2>/dev/null
        openssl rsa -pubout -in "$KEY_DIR/jwt-private.pem" \
            -out "$KEY_DIR/jwt-public.pem" 2>/dev/null
    fi
    export JWT_PRIVATE_KEY="file:$KEY_DIR/jwt-private.pem"
    export JWT_PUBLIC_KEY="file:$KEY_DIR/jwt-public.pem"
fi

echo "Starting payment-gateway"
exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=75} -jar /app/app.jar
