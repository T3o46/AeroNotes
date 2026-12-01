param(
    [Parameter(Mandatory = $true)]
    [string]$Version,
    [string]$Notes = "AeroNotes update v$Version"
)

$ErrorActionPreference = "Stop"
$env:JAVA_HOME = "C:\Users\Teo\.jdks\jdk-21.0.13.1+2"

$tag = if ($Version.StartsWith("v")) { $Version } else { "v$Version" }
$verClean = $tag.TrimStart("v")

Write-Host "Building AeroNotes $tag..."
.\gradlew.bat testDebugUnitTest assembleDebug

$apkSrc = "app\build\outputs\apk\debug\app-debug.apk"
$apkNamed = "app\build\outputs\apk\debug\AeroNotes-$tag.apk"
Copy-Item -Path $apkSrc -Destination $apkNamed -Force

Write-Host "Publishing GitHub Release $tag..."
gh release create $tag $apkNamed --title "AeroNotes $tag" --notes $Notes
Write-Host "Done! Tablets on older versions will now see the in-app update prompt."
