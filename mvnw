#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

# ----------------------------------------------------------------------------
# Apache Maven Wrapper
#
# Environment:
#   JAVA_HOME - location of a JDK home dir
#   MAVEN_OPTS - parameters passed to the Java VM
# ----------------------------------------------------------------------------

set -e

# OS detection
cygwin=false; msys=false
case "$(uname)" in
  CYGWIN*) cygwin=true ;;
  MINGW*)  msys=true ;;
esac

# Determine Java command
if [ -n "$JAVA_HOME" ]; then
  JAVACMD="$JAVA_HOME/bin/java"
  if [ ! -x "$JAVACMD" ]; then
    echo "ERROR: JAVA_HOME is set to an invalid directory: $JAVA_HOME" >&2
    exit 1
  fi
else
  # H1 门禁修复：非交互 shell（无 profile 注入的 JAVA_HOME）下 PATH 中的
  # /usr/bin/java 是 macOS stub，会以 "Unable to locate a Java Runtime" 失败。
  # 按常见安装位置回退探测：macOS 系统注册 JDK -> sdkman。
  if [ -x /usr/libexec/java_home ] && /usr/libexec/java_home >/dev/null 2>&1; then
    JAVA_HOME=$(/usr/libexec/java_home)
    JAVACMD="$JAVA_HOME/bin/java"
  elif [ -x "$HOME/.sdkman/candidates/java/current/bin/java" ]; then
    JAVA_HOME="$HOME/.sdkman/candidates/java/current"
    JAVACMD="$JAVA_HOME/bin/java"
  else
    JAVACMD="java"
    if ! command -v java >/dev/null 2>&1; then
      echo "ERROR: JAVA_HOME is not set and no 'java' command found in PATH." >&2
      exit 1
    fi
  fi
fi

# Resolve project basedir by following symlinks
PRG="$0"
while [ -h "$PRG" ]; do
  ls=$(ls -ld "$PRG" 2>/dev/null)
  link=$(expr "$ls" : '.*-> \(.*\)$' || true)
  if [ -z "$link" ]; then break; fi
  case "$link" in
    /*) PRG="$link" ;;
    *)  PRG="$(dirname "$PRG")/$link" ;;
  esac
done
MAVEN_PROJECTBASEDIR="$(cd "$(dirname "$PRG")" && pwd)"

# Cygwin path conversion
if $cygwin || $msys; then
  [ -n "$JAVA_HOME" ] && JAVA_HOME=$(cygpath --unix "$JAVA_HOME" 2>/dev/null)
fi

# Execute the wrapper (classpath + explicit main class, because the uploaded jar lacks Main-Class manifest)
MAVEN_WRAPPER_JAR="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.jar"
MAIN_CLASS=org.apache.maven.wrapper.MavenWrapperMain
exec "$JAVACMD" \
  ${MAVEN_OPTS:--Xmx512m} \
  $MAVEN_DEBUG_OPTS \
  -Dmaven.multiModuleProjectDirectory="$MAVEN_PROJECTBASEDIR" \
  -classpath "$MAVEN_WRAPPER_JAR" \
  "$MAIN_CLASS" \
  "$@"
