# Fails when a mod JAR still uses development (MCP) member names instead of the SRG names a real client has.
# A plain `jar` run, such as the one runClient triggers, writes such a JAR over the reobfuscated artifact.
[CmdletBinding()]
param(
   [Parameter(Mandatory = $true)][string]$Artifact
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

# Vanilla members every build references; in a production JAR they appear only under their SRG names.
$developmentNames = @('getMinecraft', 'displayGuiScreen', 'fontRendererObj', 'xPosition', 'yPosition')
$latin1 = [Text.Encoding]::GetEncoding(28591)
$patterns = $developmentNames | ForEach-Object {
   # Constant-pool UTF8 entry: tag 1, big-endian u2 length, then the bytes.
   [char]1 + [char]0 + [char]$_.Length + $_
}

$zip = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Artifact).Path)
try {
   $offenders = New-Object System.Collections.Generic.List[string]
   $srgSeen = $false
   foreach ($entry in $zip.Entries) {
      if (-not ($entry.FullName -like 'dev/pugrilla/*.class')) { continue }
      $stream = $entry.Open()
      try {
         $buffer = New-Object IO.MemoryStream
         $stream.CopyTo($buffer)
      } finally {
         $stream.Dispose()
      }
      $text = $latin1.GetString($buffer.ToArray())
      if ($text.Contains('func_71410_x')) { $srgSeen = $true }
      foreach ($pattern in $patterns) {
         if ($text.Contains($pattern)) {
            $offenders.Add($entry.FullName + ' uses ' + $pattern.Substring(3))
            break
         }
      }
   }
} finally {
   $zip.Dispose()
}

if ($offenders.Count -gt 0) {
   $offenders | Select-Object -First 5 | ForEach-Object { Write-Warning $_ }
   throw "The JAR is not reobfuscated ($($offenders.Count) classes use development names) and would crash a real client. Rebuild with scripts\build.ps1."
}
if (-not $srgSeen) {
   throw 'The JAR has no SRG references to Minecraft.getMinecraft; it does not look like a reobfuscated Forge mod.'
}
