#!/usr/bin/env bash
# Writes app/google-services.json: the GOOGLE_SERVICES_JSON secret if set,
# otherwise a placeholder that lets the app compile (it can't reach Firebase).
set -euo pipefail
if [ -n "${GOOGLE_SERVICES_JSON:-}" ]; then
  echo "$GOOGLE_SERVICES_JSON" > app/google-services.json
  echo "Using the GOOGLE_SERVICES_JSON secret"
  exit 0
fi
cat > app/google-services.json <<'JSON'
{
  "project_info": {
    "project_number": "000000000000",
    "project_id": "familysync-placeholder",
    "storage_bucket": "familysync-placeholder.appspot.com"
  },
  "client": [
    {
      "client_info": {
        "mobilesdk_app_id": "1:000000000000:android:0000000000000000",
        "android_client_info": { "package_name": "com.familyhub.app" }
      },
      "oauth_client": [],
      "api_key": [{ "current_key": "AIzaSyPLACEHOLDER-not-a-real-key-0000000" }],
      "services": { "appinvite_service": { "other_platform_oauth_client": [] } }
    }
  ],
  "configuration_version": "1"
}
JSON
echo "::warning::No GOOGLE_SERVICES_JSON secret: built with a placeholder Firebase config"
