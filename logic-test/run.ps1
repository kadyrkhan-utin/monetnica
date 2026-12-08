# Проверка расчётов «Монетницы» без телефона.
# Компилирует Model, Calc, Fmt, Store вместе с тестом и запускает на JVM.
# Нужен android.jar (org.json и Context для компиляции) и json-20231013.jar (настоящий org.json).
# Запуск: pwsh -File logic-test\run.ps1

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root 'app\src\main\java\com\cityray\monetnica'
$out = Join-Path $root 'logic-test\out'

$androidJar = Join-Path $env:ANDROID_SDK_ROOT 'platforms\android-30\android.jar'
if (!(Test-Path $androidJar)) { throw "нет android.jar: $androidJar (source tools/env.sh)" }

$jsonJar = Join-Path $env:TEMP 'json-20231013.jar'
if (!(Test-Path $jsonJar)) {
    Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/json/json/20231013/json-20231013.jar' `
        -OutFile $jsonJar -UseBasicParsing
}

New-Item -ItemType Directory -Force -Path $out | Out-Null

& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -cp "$androidJar;$jsonJar" -d $out `
    (Join-Path $src 'Model.java') (Join-Path $src 'Calc.java') (Join-Path $src 'Fmt.java') `
    (Join-Path $src 'Store.java') (Join-Path $PSScriptRoot 'LogicTest.java')
if ($LASTEXITCODE -ne 0) { throw "сборка теста не прошла" }

& "$env:JAVA_HOME\bin\java.exe" -cp "$out;$jsonJar;$androidJar" com.cityray.monetnica.LogicTest
exit $LASTEXITCODE
