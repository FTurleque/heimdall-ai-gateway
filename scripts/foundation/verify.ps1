<#
.SYNOPSIS
Exécute tous les contrôles de fondation. Sortie non nulle si un contrôle obligatoire échoue.
.PARAMETER Only
Noms de contrôles séparés par des virgules.
#>
param([string]$Only)
$arguments = @("$PSScriptRoot/verify.mjs")
if ($Only) { $arguments += "--only=$Only" }
& node @arguments
exit $LASTEXITCODE
