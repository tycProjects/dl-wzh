# Tes engine (Java murni)

Dijalankan tanpa Gradle, memakai modul `jdk.compiler` yang ada di JDK/JRE:

    cd app/src/main/java
    java -m jdk.compiler/com.sun.tools.javac.Main -d /tmp/t com/faris/island/engine/art/ArtworkPolicy.java ../../../../tools/engine-tests/com/faris/island/engine/art/ArtworkPolicyTest.java
    java -cp /tmp/t com.faris.island.engine.art.ArtworkPolicyTest

Tes ini tidak butuh Android. Kelas lirik (`engine/lyrics`) butuh `org.json` yang disediakan framework Android,
jadi untuk kompilasi lokal perlu stub `org.json`.
