#!/bin/sh

set -e

# Storage Security
export STORAGE_SECURITY_APIKEY="${STORAGE_API_KEY:?STORAGE_API_KEY is required}"

# Microsoft Graph
export MICROSOFT_GRAPH_CLIENTID="${MICROSOFT_CLIENT_ID:?MICROSOFT_CLIENT_ID is required}"
export MICROSOFT_GRAPH_CLIENTSECRET="${MICROSOFT_CLIENT_SECRET:?MICROSOFT_CLIENT_SECRET is required}"
export MICROSOFT_GRAPH_TENANTID="${MICROSOFT_TENANT_ID:-consumers}"
export MICROSOFT_GRAPH_REDIRECTURI="${MICROSOFT_REDIRECT_URI:?MICROSOFT_REDIRECT_URI is required}"
export MICROSOFT_GRAPH_TOKENFILE="${MICROSOFT_TOKEN_FILE:-/app/data/microsoft-tokens.json}"
export MICROSOFT_GRAPH_ROOTFOLDER="${MICROSOFT_ROOT_FOLDER:-api-onedrive}"

# OpenAPI
export OPENAPI_SERVERURL="${OPENAPI_SERVER_URL:-http://localhost:8080}"

# Server
export SERVER_PORT="${SERVER_PORT:-8080}"

echo "[OneDrive] Environment configured."
echo "[OneDrive] Starting Spring Boot..."

exec java -jar /app/app.jar