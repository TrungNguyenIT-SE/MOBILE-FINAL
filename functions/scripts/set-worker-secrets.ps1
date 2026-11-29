param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("development", "staging", "production")]
    [string]$Environment,

    [Parameter(Mandatory = $true)]
    [string]$ServiceAccountPath
)

$ErrorActionPreference = "Stop"

$configuration = @{
    development = @{
        ProjectId = "tnbank-c223d"
        SourceSet = "debug"
        WranglerEnvironment = ""
    }
    staging = @{
        ProjectId = "tnbank-staging"
        SourceSet = "staging"
        WranglerEnvironment = "staging"
    }
    production = @{
        ProjectId = "tnbank-production"
        SourceSet = "release"
        WranglerEnvironment = "production"
    }
}

$target = $configuration[$Environment]
$workspaceRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$googleServicesPath = Join-Path $workspaceRoot "app\src\$($target.SourceSet)\google-services.json"
$resolvedServiceAccountPath = (Resolve-Path -LiteralPath $ServiceAccountPath).Path

$firebaseConfig = Get-Content -LiteralPath $googleServicesPath -Raw | ConvertFrom-Json
$serviceAccountJson = Get-Content -LiteralPath $resolvedServiceAccountPath -Raw
$serviceAccount = $serviceAccountJson | ConvertFrom-Json

if ($firebaseConfig.project_info.project_id -ne $target.ProjectId) {
    throw "google-services.json belongs to '$($firebaseConfig.project_info.project_id)', expected '$($target.ProjectId)'"
}
if ($serviceAccount.project_id -ne $target.ProjectId) {
    throw "Service account belongs to '$($serviceAccount.project_id)', expected '$($target.ProjectId)'"
}
if (-not $serviceAccount.client_email -or -not $serviceAccount.private_key) {
    throw "Service-account JSON is missing client_email or private_key"
}

$webApiKey = $firebaseConfig.client[0].api_key[0].current_key
if (-not $webApiKey) {
    throw "FIREBASE_WEB_API_KEY was not found in $googleServicesPath"
}

$wranglerEnvironment = "--env=$($target.WranglerEnvironment)"
Write-Host "Uploading secrets for $Environment -> $($target.ProjectId)..."
$webApiKey | & npx wrangler secret put FIREBASE_WEB_API_KEY $wranglerEnvironment
if ($LASTEXITCODE -ne 0) { throw "Unable to upload FIREBASE_WEB_API_KEY" }
$serviceAccountJson | & npx wrangler secret put GOOGLE_SERVICE_ACCOUNT_JSON $wranglerEnvironment
if ($LASTEXITCODE -ne 0) { throw "Unable to upload GOOGLE_SERVICE_ACCOUNT_JSON" }

Write-Host "Secret names for ${Environment}:"
& npx wrangler secret list $wranglerEnvironment
if ($LASTEXITCODE -ne 0) { throw "Unable to list Worker secrets" }

Remove-Variable webApiKey, serviceAccountJson, serviceAccount, firebaseConfig
