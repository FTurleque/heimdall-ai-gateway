#Requires -Version 5.1
$ErrorActionPreference = "Stop"
node "$PSScriptRoot/bench.mjs" @args
exit $LASTEXITCODE
