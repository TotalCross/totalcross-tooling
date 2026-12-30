#!/usr/bin/env bash
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
umask 077
unset MAVEN_ARGS MAVEN_OPTS GRADLE_OPTS _JAVA_OPTIONS JDK_JAVA_OPTIONS
export MAVEN_SKIP_RC=true
"$JAVA_HOME/bin/javac" -version | grep -E '^javac 17[.]'

mkdir "$3"
out=$(cd "$3" && pwd)
git -C "$1" rev-parse --verify "$2^{commit}" > "$out/commit"
git -C "$1" archive "$(cat "$out/commit")" tooling-java gradle-plugin maven-plugin LICENSE NOTICE | tar -x -C "$out"
cd "$out"
export HOME="$out/home" GRADLE_USER_HOME="$out/gradle"
export JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -XX:ActiveProcessorCount=2 -Dapple.awt.UIElement=true -Duser.home=$HOME"
mkdir home repo
if [[ -n ${WRAPPER_DISTS:-} ]]; then
  mkdir -p gradle/wrapper/dists
  cp -R "$WRAPPER_DISTS/gradle-9.6.1-all" gradle/wrapper/dists/
fi
echo '<settings/>' > settings.xml
v=$(sed -n 's/^toolingVersion=//p' tooling-java/gradle.properties)
[[ $v == 3.0.0 ]]
cat > legal.gradle <<'END'
allprojects {
    tasks.withType(org.gradle.api.tasks.bundling.Jar).configureEach {
        def dir = rootProject.name == 'tooling-java' ? rootDir.parentFile : rootDir
        from([new File(dir, 'LICENSE'), new File(dir, 'NOTICE')]) { into 'META-INF' }
    }
    tasks.withType(Javadoc).configureEach { options.noTimestamp = true }
}
END
stage() {
  bash gradlew --no-daemon --max-workers=1 --warning-mode all -Dmaven.repo.local="$out/empty" -Dorg.gradle.jvmargs="-Duser.home=$HOME -Dmaven.repo.local=$out/empty" -I "$out/legal.gradle" -PreleaseMode=true \
    -PstagingRepo="file://$out/repo" --console=plain "$@" publishAllPublicationsToStagingRepository
}
(cd tooling-java && stage test) >java.log 2>&1
(cd gradle-plugin && stage -PtoolingRepository="file://$out/repo" test validatePlugins validatePluginPortalMetadata) >gradle.log 2>&1
cd maven-plugin
mkdir -p src/main/resources/META-INF
cp LICENSE NOTICE src/main/resources/META-INF/
mvn -B -ntp -s ../settings.xml -gs ../settings.xml -Dmaven.repo.local="$out/m2" \
  -Dproject.build.outputTimestamp=2026-01-01T00:00:00Z -Dnotimestamp=true \
  -DreleaseMode=true -Dtooling.repository="file://$out/repo" -Pinvoker-it clean verify >../maven.log 2>&1
dest="$out/repo/com/totalcross/totalcross-maven-plugin/$v"
mkdir -p "$dest"
cp target/totalcross-maven-plugin-*.jar "$dest/"
sed -e "s|\${revision}|$v|g;s|\${tooling.version}|$v|g" pom.xml >"$dest/totalcross-maven-plugin-$v.pom"
