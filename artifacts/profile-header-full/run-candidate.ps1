$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
Set-Location -LiteralPath 'C:/Users/User/.codex/worktrees/andreyna-header-full/olena/android'
& ./gradlew.bat :app:recordPaparazziDebug --tests '*ProfileFixedHeaderParityTest*' --tests '*ProfileHeaderCompositionTest*' --tests '*ProfileHeaderBehaviorTest*' :app:compileDebugAndroidTestKotlin --max-workers=1 --no-daemon '-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8' '-Pkotlin.compiler.execution.strategy=in-process' *> ../artifacts/profile-header-full/candidate.log
$LASTEXITCODE | Set-Content ../artifacts/profile-header-full/candidate.exit
