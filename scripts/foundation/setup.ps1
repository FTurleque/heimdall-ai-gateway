<#
.SYNOPSIS
Diagnostique et initialise les outils de gouvernance épinglés du dépôt.
.PARAMETER Check
Vérifie seulement, sans rien écrire.
#>
param([switch]$Check)
$arguments = @("$PSScriptRoot/setup.mjs")
if ($Check) { $arguments += '--check' }
& node @arguments
exit $LASTEXITCODE
