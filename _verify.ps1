# P-Pay tree verification
# P-Pay tree verification
param(
    [string]$Root = $PSScriptRoot,
    [switch]$Verbose
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path "$Root/_manifest.json")) {
    Write-Host "ERROR: $Root/_manifest.json not found. Run the scaffold first." -ForegroundColor Red
    exit 1
}

$manifest = Get-Content "$Root/_manifest.json" -Raw | ConvertFrom-Json

$missingDirs  = @()
$missingFiles = @()
$emptyFiles   = @()

foreach ($d in $manifest.directories) {
    $full = Join-Path $Root $d
    if (-not (Test-Path $full -PathType Container)) {
        $missingDirs += $d
    }
}

foreach ($f in $manifest.files) {
    $full = Join-Path $Root $f
    if (-not (Test-Path $full -PathType Leaf)) {
        $missingFiles += $f
    } elseif ((Get-Item $full).Length -eq 0) {
        $emptyFiles += $f
    }
}

Write-Host "`n=== P-Pay Tree Verification ===" -ForegroundColor Cyan
Write-Host "Root: $Root"
Write-Host ""

Write-Host "Directories expected : $($manifest.directories.Count)"
Write-Host "Files expected       : $($manifest.files.Count)"
Write-Host ""

if ($missingDirs.Count -eq 0) {
    Write-Host "[OK] All directories present." -ForegroundColor Green
} else {
    Write-Host "[FAIL] Missing directories ($($missingDirs.Count)):" -ForegroundColor Red
    $missingDirs | ForEach-Object { Write-Host "  - $_" -ForegroundColor Red }
}

if ($missingFiles.Count -eq 0) {
    Write-Host "[OK] All files present." -ForegroundColor Green
} else {
    Write-Host "[FAIL] Missing files ($($missingFiles.Count)):" -ForegroundColor Red
    $missingFiles | ForEach-Object { Write-Host "  - $_" -ForegroundColor Red }
}

if ($emptyFiles.Count -eq 0) {
    Write-Host "[OK] No zero-byte files." -ForegroundColor Green
} else {
    Write-Host "[WARN] Zero-byte files ($($emptyFiles.Count)):" -ForegroundColor Yellow
    $emptyFiles | ForEach-Object { Write-Host "  - $_" -ForegroundColor Yellow }
}

$totalIssues = $missingDirs.Count + $missingFiles.Count
Write-Host ""
if ($totalIssues -eq 0) {
    Write-Host "RESULT: PASS - tree is complete." -ForegroundColor Green
    exit 0
} else {
    Write-Host "RESULT: FAIL - $totalIssues issue(s) found." -ForegroundColor Red
    exit 1
}
