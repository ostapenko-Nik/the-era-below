# Runs the mod with Sodium, Iris and three shader packs, in a game folder of its own (run-shaders).
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = 'Tls12'
Set-Location -LiteralPath $PSScriptRoot
$game = Join-Path $PSScriptRoot 'run-shaders'
$only = New-Object Threading.Mutex($false, 'TheEraBelowShaders')
$free = try { $only.WaitOne(0) } catch [Threading.AbandonedMutexException] { $true }
if (-not $free) {
	Write-Host 'This command is already running in another window. Wait for the game to open there.'
	exit 1
}
$cdn = 'https://cdn.modrinth.com/data/'
$files = @(
	@('mods', 'sodium-fabric-0.6.13+mc1.21.1.jar', 'AANobbMI/versions/u1OEbNKx/sodium-fabric-0.6.13%2Bmc1.21.1.jar', '928a2598178c3a58b0638bab842f467d2e49251a'),
	@('mods', 'iris-fabric-1.8.8+mc1.21.1.jar', 'YL57xq9U/versions/zsoi0dso/iris-fabric-1.8.8%2Bmc1.21.1.jar', '4e0df4011503b4b36ba69877ea7247c1a47fea00'),
	@('shaderpacks', 'ComplementaryReimagined_r5.10.1.zip', 'HVnmMxH1/versions/fokAwHpM/ComplementaryReimagined_r5.10.1.zip', '7fc947d1e7032616e39d6adf8a7c5e6fc171b807'),
	@('shaderpacks', 'BSL_v10.1.10.zip', 'Q1vvjJYV/versions/7va59jcf/BSL_v10.1.10.zip', 'c9e4e5a1b3be923201347335a8e3fbd152b4147e'),
	@('shaderpacks', 'MakeUp-UltraFast-9.6b.zip', 'izsIPI7a/versions/lmC9ppNR/MakeUp-UltraFast-9.6b.zip', 'a9c8a6e6282baa102002a59a848430346ea81996')
)
foreach ($f in $files) {
	$dir = Join-Path $game $f[0]
	$to = Join-Path $dir $f[1]
	New-Item -ItemType Directory -Force $dir | Out-Null
	if (-not (Test-Path -LiteralPath $to)) {
		# Under a temporary name until it is complete; an interrupted download goes on where it stopped.
		$part = "$to.part"
		Write-Host "Downloading $($f[1]) from modrinth.com"
		& curl.exe -L --fail --retry 5 --retry-all-errors -C - --progress-bar -o $part ($cdn + $f[2])
		if ($LASTEXITCODE -ne 0) { throw "Could not download $($f[1]). Run the command again, it will continue from the same place." }
		if ((Get-FileHash -LiteralPath $part -Algorithm SHA1).Hash -ne $f[3]) {
			Remove-Item -LiteralPath $part
			throw "$($f[1]) arrived damaged. Run the command again."
		}
		Move-Item -LiteralPath $part -Destination $to
	}
}
$iris = Join-Path $game 'config\iris.properties'
if (-not (Test-Path -LiteralPath $iris)) {
	New-Item -ItemType Directory -Force (Split-Path $iris) | Out-Null
	[IO.File]::WriteAllLines($iris, @('enableShaders=true', 'shaderPack=ComplementaryReimagined_r5.10.1.zip'))
}
$options = Join-Path $game 'options.txt'
if (-not (Test-Path -LiteralPath $options)) {
	[IO.File]::WriteAllLines($options, @('lang:ru_ru', 'renderDistance:12', 'simulationDistance:8'))
}
$java = @("$PSScriptRoot\.jdk", 'C:\Users\Public\CodexTools\java21\jdk-21.0.12.1+1') | Where-Object { Test-Path -LiteralPath "$_\bin\java.exe" } | Select-Object -First 1
if ($java) { $env:JAVA_HOME = $java }
& "$PSScriptRoot\gradlew.bat" runShaders
