[CmdletBinding()]
param([switch]$SemAbrir)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
$ativos = Join-Path $raiz 'src\main\resources\static'
function Ler-RecursoGuia([string]$Arquivo) {
    [IO.File]::ReadAllText($Arquivo, [Text.Encoding]::UTF8)
}
function Consultar-FerramentaGuia([string]$Nome, [string]$Argumentos) {
    $comando = Get-Command $Nome -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (!$comando) { return '' }
    $processo = New-Object Diagnostics.Process
    $processo.StartInfo.FileName = $comando.Source
    $processo.StartInfo.Arguments = $Argumentos
    $processo.StartInfo.UseShellExecute = $false
    $processo.StartInfo.CreateNoWindow = $true
    $processo.StartInfo.RedirectStandardOutput = $true
    $processo.StartInfo.RedirectStandardError = $true
    try {
        if (!$processo.Start()) { return '' }
        $texto = $processo.StandardOutput.ReadToEndAsync()
        $erros = $processo.StandardError.ReadToEndAsync()
        if (!$processo.WaitForExit(6000)) { $processo.Kill(); return '' }
        if ($processo.ExitCode -eq 0) { return $texto.Result.Replace([string][char]0, '') }
    } catch { return '' } finally { $processo.Dispose() }
    return ''
}
function Obter-VersaoGuia([string]$Texto) {
    [regex]::Match($Texto, '\d+(\.\d+){1,3}').Value
}
$dados = @{
    so = 'Windows'
    versao = [Environment]::OSVersion.Version.ToString()
    cpu = [Environment]::ProcessorCount
    rede = [Net.NetworkInformation.NetworkInterface]::GetIsNetworkAvailable()
    escrita = $true
    portas = $false
    ocupadas = @()
    guia = $false
}
try {
    $sistema = Get-CimInstance Win32_OperatingSystem
    $dados.versao = $sistema.Version
    $dados.ram = [Math]::Round($sistema.FreePhysicalMemory / 1MB, 2)
    $unidade = [IO.DriveInfo]::new($sistema.SystemDrive)
    $dados.disco = [Math]::Round($unidade.AvailableFreeSpace / 1GB, 2)
    $dados.virtual = (Get-CimInstance Win32_ComputerSystem).HypervisorPresent -or
        [bool](Get-CimInstance Win32_Processor | Where-Object VirtualizationFirmwareEnabled)
} catch { Write-Verbose 'Inventario parcial do Windows.' }
$dados.wsl = (Consultar-FerramentaGuia wsl.exe '--list --verbose') -match '(?m)\s2\s*$'
$motor = Consultar-FerramentaGuia docker.exe 'info --format "{{.OSType}} {{.ServerVersion}}"'
$dados.motor = $motor -match '^linux '
$dados.docker = Obter-VersaoGuia $motor
$dados.compose = Obter-VersaoGuia (Consultar-FerramentaGuia docker.exe 'compose version --short')
$dados.java = Obter-VersaoGuia (Consultar-FerramentaGuia javac.exe '-version')
try {
    $ativas = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    $dados.ocupadas = @(8081,8082,8083,8084,8025,3000,3100,8000,3201,3202,3001,5678 | Where-Object { $_ -in $ativas.Port })
    $dados.portas = $true
} catch { Write-Verbose 'Consulta de portas indisponivel.' }
$pagina = Consultar-FerramentaGuia curl.exe '-q -s --noproxy "*" --max-time 3 --max-filesize 524288 -i http://localhost:8081/instalacao'
$dados.guia = $pagina -match '(?im)id="instalacao-form"|^Location: /entrar\s*$'

$css = Ler-RecursoGuia (Join-Path $ativos 'css\assinatura.css')
$css = $css.Replace('@import url("/css/acoes-firma.css");', (Ler-RecursoGuia (Join-Path $ativos 'css\acoes-firma.css')))
foreach ($fonte in 'archivo-black.ttf','inter-variable.ttf') {
    $bytes = [IO.File]::ReadAllBytes((Join-Path $ativos "fonts\$fonte"))
    $css = $css.Replace("/fonts/$fonte", 'data:font/ttf;base64,' + [Convert]::ToBase64String($bytes))
}
$html = Ler-RecursoGuia (Join-Path $PSScriptRoot 'diagnostico.html')
$json = ($dados | ConvertTo-Json -Compress).Replace('<', '\u003c')
$html = $html.Replace('application/json">{}', 'application/json">' + $json)
$html = $html.Replace('/* ESTILO */', $css).Replace('/* DIAGNOSTICO */', (Ler-RecursoGuia (Join-Path $PSScriptRoot 'diagnostico.js')))
$saida = Join-Path ([IO.Path]::GetTempPath()) ("afirma-" + [Guid]::NewGuid().ToString('N') + '.html')
[IO.File]::WriteAllText($saida, $html, [Text.Encoding]::UTF8)
Write-Output $saida
if (!$SemAbrir) { Invoke-Item -LiteralPath $saida }
