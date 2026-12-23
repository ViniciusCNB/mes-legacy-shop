#Requires -Version 5.1
[CmdletBinding()]
param(
    # Full commit of the reviewed origin; the application is exported from it, never from the working tree.
    [Parameter(Mandatory = $true)][ValidatePattern('^[0-9a-f]{40}$')][string]$Baseline,
    # Folder in experiments/v3 with prompt.txt and, when justified, the extra files of that configuration.
    [ValidatePattern('^[a-z0-9-]+$')][string]$Configuration = 'p0',
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '../.experiment-local/input-v3')
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$source = (Resolve-Path (Join-Path $PSScriptRoot "v3/$Configuration")).Path
$output = [IO.Path]::GetFullPath($OutputDirectory)
$archive = Join-Path $output "mes-legacy-shop-v3-$Configuration.zip"
$manifest = Join-Path $output "mes-legacy-shop-v3-$Configuration.manifest.json"
$prompt = Join-Path $output "mes-legacy-shop-v3-$Configuration.prompt.txt"
$utf8 = [Text.UTF8Encoding]::new($false)
$tracked = @('.env.example', '.gitattributes', '.gitignore',
    '.mvn/wrapper/maven-wrapper.properties', 'compose.yaml', 'mvnw', 'mvnw.cmd', 'pom.xml', 'src')

if (@($archive, $manifest, $prompt | Where-Object { Test-Path -LiteralPath $_ }).Count) {
    throw "Saída já existe em $output. Use outro diretório para preservar a evidência."
}
[IO.Directory]::CreateDirectory($output) | Out-Null

& git -C $repo archive --format=zip "--output=$archive" $Baseline -- @tracked
if ($LASTEXITCODE -ne 0) { throw "Falha ao exportar a aplicação do commit $Baseline." }

try {
    # The prompt is sent as the first message; only the other files of the configuration join the project.
    $prefix = $source.Length + 1
    $extras = @(Get-ChildItem -LiteralPath $source -Recurse -File -Force |
        Where-Object { $_.FullName -ne (Join-Path $source 'prompt.txt') } | Sort-Object FullName)
    $added = @()
    $zip = [IO.Compression.ZipFile]::Open($archive, [IO.Compression.ZipArchiveMode]::Update)
    try {
        foreach ($file in $extras) {
            $path = $file.FullName.Substring($prefix).Replace('\', '/')
            if ($zip.GetEntry($path)) { throw "O arquivo $path já existe na aplicação." }
            $entry = $zip.CreateEntry($path, [IO.Compression.CompressionLevel]::Optimal)
            $writer = [IO.StreamWriter]::new($entry.Open(), $utf8)
            try { $writer.Write([IO.File]::ReadAllText($file.FullName, $utf8).Replace("`r", '')) } finally { $writer.Dispose() }
            $added += $path
        }
    } finally { $zip.Dispose() }

    $zip = [IO.Compression.ZipFile]::OpenRead($archive)
    try {
        $files = @(foreach ($entry in ($zip.Entries | Where-Object Name | Sort-Object FullName)) {
            $stream = $entry.Open()
            try {
                [ordered]@{ path = $entry.FullName; sha256 = (Get-FileHash -InputStream $stream).Hash.ToLowerInvariant() }
            } finally { $stream.Dispose() }
        })
    } finally { $zip.Dispose() }

    $text = [IO.File]::ReadAllText((Join-Path $source 'prompt.txt'), $utf8).Replace("`r", '')
    [IO.File]::WriteAllText($prompt, $text, $utf8)
    $record = [ordered]@{
        protocol = 'mes-boot42-v3'
        configuration = $Configuration
        baseline_commit = $Baseline
        java_from = '8'
        spring_boot_from = '2.1.18.RELEASE'
        java_to = '25'
        spring_boot_to = '4.2.1'
        archive_sha256 = (Get-FileHash -LiteralPath $archive).Hash.ToLowerInvariant()
        prompt_sha256 = (Get-FileHash -LiteralPath $prompt).Hash.ToLowerInvariant()
        extra_files = $added
        files = $files
    }
    [IO.File]::WriteAllText($manifest, ($record | ConvertTo-Json -Depth 4) + [char]10, $utf8)
} catch {
    foreach ($file in @($archive, $prompt)) {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file }
    }
    throw
}
[pscustomobject]@{ Archive = $archive; Prompt = $prompt; Files = $files.Count; Extras = $added.Count
    ArchiveSha256 = $record.archive_sha256; PromptSha256 = $record.prompt_sha256 }
