# OneDrive-Connection

export MICROSOFT_CLIENT_ID="..."
export MICROSOFT_CLIENT_SECRET="..."
export MICROSOFT_TENANT_ID="consumers"
export MICROSOFT_REDIRECT_URI="http://localhost:8080/api/v1/auth/microsoft/callback"
export MICROSOFT_TOKEN_FILE="./data/microsoft-tokens.json"
export STORAGE_API_KEY="..."

mvn spring-boot:run