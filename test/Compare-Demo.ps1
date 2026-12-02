param(
    [string]$BaseUrl = 'http://127.0.0.1:8181',
    [string]$Java = 'java',
    [long]$Seed = 42,
    [switch]$CustomSettings
)
# Run from the repository root with the demo server running.
$ErrorActionPreference = 'Stop'
$files = Invoke-RestMethod "$BaseUrl/api/examples"
if (!$files.Count) { throw 'No examples found.' }
foreach ($file in $files) {
    $encoded = [Uri]::EscapeDataString($file)
    $url = "$BaseUrl/api/run?file=$encoded&seed=$Seed"
    $gaArgs = @()
    if ($CustomSettings) {
        $url += '&population=35&generations=25&crossover=0.75&mutation=0.25&tournament=4&elites=1'
        $gaArgs = @('35', '25', '0.75', '0.25', '4', '1')
    }
    $run = Invoke-RestMethod $url
    $cli = @(& $Java -cp out planner.app.Main "examples/$file" $Seed @gaArgs)
    if ($LASTEXITCODE -ne 0) { throw "Console failed for $file" }

    function Number($value, $digits) {
        $value.ToString("F$digits", [Globalization.CultureInfo]::InvariantCulture)
    }
    function Route($order) {
        (@(0) + $order + @(0) | ForEach-Object { $run.points[$_][0] }) -join ' -> '
    }
    $improvement = if ($null -eq $run.improvement) { 'N/A (zero baseline)' } else { "$(Number $run.improvement 2)%" }
    $expected = @(
        "Input order: $(Route $run.baseline)"
        "Distance $(Number $run.initial 6) units"
        "GA best: $(Route $run.order)"
        "Distance $(Number $run.distance 6) units"
        "Improvement $improvement"
        "GA route valid: $($run.valid.ToString().ToLowerInvariant())"
        'Convergence (best-so-far distance at generation 0 and each decrease):'
    )
    for ($i = 0; $i -lt $run.history.Count; $i++) {
        if ($i -eq 0 -or $run.history[$i] -lt $run.history[$i-1]) {
            $expected += "  $i  $(Number $run.history[$i] 6)"
        }
    }
    $expected += "Final generation evaluated: $($run.history.Count-1)"
    $actual = @($cli | Select-Object -Skip 1 | Where-Object { $_ -notlike 'GA time *' })
    if (($actual -join "`n") -cne ($expected -join "`n")) { throw "Console and HTTP disagree for $file" }
    Write-Output "$file ($($run.order.Count) deliveries): routes, metrics and convergence match"
}
