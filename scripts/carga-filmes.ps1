<#
.SYNOPSIS
    Cadastra as categorias e os filmes de demonstração do CarboFlix pela API.

.DESCRIPTION
    Lê scripts/filmes-demo.json, entra com uma conta já cadastrada e cria as
    categorias e os filmes que ainda não existem (compara pelo nome/título,
    sem diferenciar maiúsculas). Pode rodar mais de uma vez sem duplicar nada.

    Funciona no Windows PowerShell 5.1 e no PowerShell 7.

.EXAMPLE
    # API local
    .\scripts\carga-filmes.ps1 -Email gustavo@carboflix.com

.EXAMPLE
    # API no Render (a primeira chamada pode levar ~1 minuto se o serviço estiver hibernando)
    .\scripts\carga-filmes.ps1 -BaseUrl https://carboflix-2owg.onrender.com -Email gustavo@carboflix.com
#>
param(
    [string] $BaseUrl = "http://localhost:8080",
    [Parameter(Mandatory = $true)] [string] $Email,
    [System.Security.SecureString] $Senha,
    [string] $Arquivo = (Join-Path $PSScriptRoot "filmes-demo.json")
)

$ErrorActionPreference = "Stop"
$BaseUrl = $BaseUrl.TrimEnd("/")

# Chama a API enviando e lendo JSON em UTF-8 (o PowerShell 5.1 erra os acentos se não for assim).
function Invoke-Api {
    param([string] $Metodo, [string] $Caminho, $Corpo, [string] $Token)

    $parametros = @{
        Uri             = "$BaseUrl$Caminho"
        Method          = $Metodo
        Headers         = @{ Accept = "application/json" }
        UseBasicParsing = $true
        TimeoutSec      = 120
    }
    if ($Token) { $parametros.Headers.Authorization = "Bearer $Token" }
    if ($null -ne $Corpo) {
        $json = $Corpo | ConvertTo-Json -Depth 5 -Compress
        $parametros.Body = [System.Text.Encoding]::UTF8.GetBytes($json)
        $parametros.ContentType = "application/json; charset=utf-8"
    }

    $resposta = Invoke-WebRequest @parametros
    $texto = [System.Text.Encoding]::UTF8.GetString($resposta.RawContentStream.ToArray())
    if ([string]::IsNullOrWhiteSpace($texto)) { return $null }
    return $texto | ConvertFrom-Json
}

if (-not (Test-Path $Arquivo)) { throw "Arquivo não encontrado: $Arquivo" }
$dados = Get-Content -Path $Arquivo -Raw -Encoding UTF8 | ConvertFrom-Json

if (-not $Senha) { $Senha = Read-Host -AsSecureString "Senha de $Email" }
$ponteiro = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Senha)
try {
    $senhaTexto = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ponteiro)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ponteiro)
}

Write-Host "Entrando em $BaseUrl como $Email..."
$login = Invoke-Api -Metodo POST -Caminho "/auth/login" -Corpo @{ email = $Email; senha = $senhaTexto }
$token = $login.token
$senhaTexto = $null

# Categorias: cria as que faltam e guarda nome -> id.
$categoriaIds = @{}
foreach ($c in @(Invoke-Api -Metodo GET -Caminho "/categorias" -Token $token)) {
    $categoriaIds[$c.nome.ToLowerInvariant()] = $c.id
}
$categoriasCriadas = 0
foreach ($c in $dados.categorias) {
    if (-not $categoriaIds.ContainsKey($c.nome.ToLowerInvariant())) {
        $nova = Invoke-Api -Metodo POST -Caminho "/categorias" -Token $token -Corpo @{ nome = $c.nome; descricao = $c.descricao }
        $categoriaIds[$nova.nome.ToLowerInvariant()] = $nova.id
        $categoriasCriadas++
    }
}
Write-Host "Categorias: $categoriasCriadas criada(s), $($categoriaIds.Count) no total."

# Filmes: cria os que ainda não existem (pelo título).
$titulos = @{}
foreach ($f in @(Invoke-Api -Metodo GET -Caminho "/filmes" -Token $token)) {
    $titulos[$f.titulo.ToLowerInvariant()] = $true
}
$filmesCriados = 0
$filmesExistentes = 0
foreach ($f in $dados.filmes) {
    if ($titulos.ContainsKey($f.titulo.ToLowerInvariant())) {
        $filmesExistentes++
        continue
    }
    $ids = @($f.categorias | ForEach-Object { $categoriaIds[$_.ToLowerInvariant()] })
    $corpo = @{
        titulo                  = $f.titulo
        sinopse                 = $f.sinopse
        anoLancamento           = $f.anoLancamento
        duracaoMin              = $f.duracaoMin
        classificacaoIndicativa = $f.classificacaoIndicativa
        posterUrl               = $null
        categoriaIds            = $ids
    }
    Invoke-Api -Metodo POST -Caminho "/filmes" -Token $token -Corpo $corpo | Out-Null
    $filmesCriados++
    Write-Host "  + $($f.titulo)"
}
Write-Host "Filmes: $filmesCriados criado(s), $filmesExistentes já existia(m)."
Write-Host "Pronto."
