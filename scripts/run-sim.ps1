param(
    [int]$Spins = 1000000,
    [long]$Seed = 12345,
    [string]$OutFile = '',
    [switch]$PassThru
)

$errorMessage = ''

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$reportDir = Join-Path $projectRoot 'report'
$runLogPath = Join-Path $reportDir 'simulation_run_log.csv'
$runsDir = Join-Path $reportDir 'runs'
$startedAt = Get-Date
$executionStatus = 'FAILED'
$simText = ''

# Ensure the report directory exists
if (-not (Test-Path -Path $reportDir)) {
    New-Item -ItemType Directory -Path $reportDir | Out-Null
}
if (-not (Test-Path -Path $runsDir)) {
    New-Item -ItemType Directory -Path $runsDir | Out-Null
}

function Write-Utf8NoBom {
    param(
        [string]$Path,
        [string]$Content
    )

    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($Path, $Content, $utf8NoBom)
}

function Get-RunMetrics {
    param([string]$SimulationText)

    $metrics = [ordered]@{}

    $singlePatterns = [ordered]@{
        total_rtp_percent = 'OVERALL RESULT.*?RTP\s*:\s*([0-9.]+)%'
        overall_game_win_variance = 'OVERALL RESULT.*?Variance\\(P\\)\s*/\s*Round\s*:\s*([0-9.]+)'
        overall_game_win_sample_variance = 'OVERALL RESULT.*?Variance\\(S\\)\s*/\s*Round\s*:\s*([0-9.]+)'
        p_win_ge_15x_percent = 'OVERALL RESULT.*?P\(Win >= 15x\)\s*:\s*([0-9.]+)%'
        main_game_rtp_percent = 'MAIN GAME RESULT.*?RTP\s*:\s*([0-9.]+)%'
        main_game_hit_frequency_percent = 'MAIN GAME RESULT.*?Hit Frequency[^:]*:\s*([0-9.]+)%'
        main_game_bonus_round_trigger_percent = 'MAIN GAME RESULT.*?Bonus Round Trigger(?: Rate)?\s*:.*?([0-9.]+)%'
        main_game_bonus_trigger_inverse_spins = 'MAIN GAME RESULT.*?Bonus Round Trigger Rate.*?\(1\s+in\s+([0-9]+(?:\.[0-9]+)?)\s+spins\)'
        bonus_game_rtp_percent = 'BONUS GAME RESULT.*?RTP\s*:\s*([0-9.]+)%'
    }

    foreach ($key in $singlePatterns.Keys) {
        $m = [regex]::Match($SimulationText, $singlePatterns[$key], [System.Text.RegularExpressions.RegexOptions]::Singleline -bor [System.Text.RegularExpressions.RegexOptions]::IgnoreCase)
        if ($m.Success) {
            $metrics[$key] = [double]::Parse($m.Groups[1].Value, [System.Globalization.CultureInfo]::InvariantCulture)
        }
    }

    return $metrics
}

Push-Location $projectRoot

try {
    if (-not (Test-Path -Path 'out')) {
        New-Item -ItemType Directory -Path 'out' | Out-Null
    }

    $sources = Get-ChildItem -Recurse -Filter '*.java' -Path 'src' |
        Sort-Object FullName |
        ForEach-Object { $_.FullName }

    if (-not $sources -or $sources.Count -eq 0) {
        throw 'No Java sources found under src/.'
    }

    javac -d out $sources

    $outFilePath = $null

    if (-not [string]::IsNullOrWhiteSpace($OutFile)) {
        $outFilePath = if ([System.IO.Path]::IsPathRooted($OutFile)) {
            $OutFile
        }
        else {
            Join-Path $projectRoot $OutFile
        }

        $outDir = Split-Path -Parent $outFilePath
        if ($outDir -and -not (Test-Path -Path $outDir)) {
            New-Item -ItemType Directory -Path $outDir | Out-Null
        }
    }

    if (-not (Test-Path -Path (Join-Path $projectRoot 'src/SlotSimulationApp.java'))) {
        throw 'No Java entry point found. Expected src/SlotSimulationApp.java.'
    }
    $mainClass = 'SlotSimulationApp'

    $javaArgs = @(
        '-Duser.language=en',
        '-Duser.country=US',
        '-Dfile.encoding=UTF-8',
        '-cp', 'out',
        $mainClass,
        $Spins,
        $Seed
    )

    $simLines = & java @javaArgs 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "Simulation failed with exit code $LASTEXITCODE"
    }

    $simText = ($simLines | Out-String)
    if ($outFilePath) {
        Write-Utf8NoBom -Path $outFilePath -Content $simText
    }

    $executionStatus = 'SUCCESS'

    if ($PassThru) {
        Write-Output $simText
    }

    if ($outFilePath) {
        Write-Host "Wrote $outFilePath"
    }
}
catch {
    $errorMessage = $_.Exception.Message
    throw
}
finally {
    $endedAt = Get-Date
    $durationMs = [int][Math]::Round((New-TimeSpan -Start $startedAt -End $endedAt).TotalMilliseconds)
    $durationSeconds = [Math]::Round($durationMs / 1000.0, 1)

    $startedAtText = $startedAt.ToString('yyyy-MM-dd HH:mm:ss')
    $runId = $startedAtText
    $runFileId = $startedAtText.Replace(' ', '_').Replace(':', '-')

    $runResultsPath = Join-Path $runsDir "$runFileId.results.txt"

    $runMetrics = if (-not [string]::IsNullOrWhiteSpace($simText)) { Get-RunMetrics -SimulationText $simText } else { [ordered]@{} }

    $mainGameRtpPercent = if ($runMetrics.Contains('main_game_rtp_percent')) { $runMetrics['main_game_rtp_percent'] } else { '' }
    $bonusGameRtpPercent = if ($runMetrics.Contains('bonus_game_rtp_percent')) { $runMetrics['bonus_game_rtp_percent'] } else { '' }
    $mainGameHitFrequencyPercent = if ($runMetrics.Contains('main_game_hit_frequency_percent')) { $runMetrics['main_game_hit_frequency_percent'] } else { '' }
    $mainGameBonusRoundTriggerPercent = if ($runMetrics.Contains('main_game_bonus_round_trigger_percent')) { $runMetrics['main_game_bonus_round_trigger_percent'] } else { '' }

    # write run results text only when simulation output exists
    if (-not [string]::IsNullOrWhiteSpace($simText)) {
        Write-Utf8NoBom -Path $runResultsPath -Content $simText
    }

    $invariant = [System.Globalization.CultureInfo]::InvariantCulture

    # Compute a clean numeric fraction for bonus round triggers (percent -> fraction)
        $mainGameBonusTriggerInverseSpins = if ($runMetrics.Contains('main_game_bonus_trigger_inverse_spins')) { $runMetrics['main_game_bonus_trigger_inverse_spins'] } else { '' }

        # Report bonus round trigger fraction as "1/x" using the inverse-spins capture
        if ($mainGameBonusTriggerInverseSpins -ne '') {
            $invSpinsText = $mainGameBonusTriggerInverseSpins.ToString('0.0########', [System.Globalization.CultureInfo]::InvariantCulture)
            $mainGameBonusRoundTriggerFraction = "1/$invSpinsText"
        }
        else {
            # No inverse-spins captured; leave empty (no backward-compat conversions)
            $mainGameBonusRoundTriggerFraction = ''
        }

    $runRecord = [PSCustomObject]@{
        run_id = $runId
        paid_spin_count = $Spins.ToString('N0', $invariant)
        seed = if ($null -eq $Seed) { '' } else { $Seed.ToString($invariant) }
        main_game_rtp_percent = if ($mainGameRtpPercent -eq '') { '' } else { $mainGameRtpPercent.ToString('0.0000', $invariant) }
        main_game_hit_frequency_percent = if ($mainGameHitFrequencyPercent -eq '') { '' } else { $mainGameHitFrequencyPercent.ToString('0.0000', $invariant) }
        main_game_bonus_round_trigger_fraction = $mainGameBonusRoundTriggerFraction
        bonus_game_rtp_percent = if ($bonusGameRtpPercent -eq '') { '' } else { $bonusGameRtpPercent.ToString('0.0000', $invariant) }
        execution_status = $executionStatus
        error_message = $errorMessage
        duration_seconds = if ($null -eq $durationSeconds) { '' } else { $durationSeconds.ToString('0.0', $invariant) }
    }

    if (Test-Path -Path $runLogPath) {
        $runRecord | Export-Csv -Path $runLogPath -NoTypeInformation -Append -Encoding UTF8
    }
    else {
        $runRecord | Export-Csv -Path $runLogPath -NoTypeInformation -Encoding UTF8
    }

    # no separate compact summary row — Export-Csv above is authoritative

    if (-not [string]::IsNullOrWhiteSpace($simText)) {
        Write-Host "Wrote $runResultsPath"
    }
    Write-Host "Wrote $runLogPath"
    Pop-Location
}
