# Reliz imzosi

Kalitni o‘z kompyuteringizda yarating, repoga qo‘shmang, zaxirasini saqlang:

    keytool -genkeypair -v -keystore ozkey-release.jks -alias ozkey -keyalg RSA -keysize 4096 -validity 10000
    OZKEY_KEYSTORE=$PWD/ozkey-release.jks OZKEY_STORE_PASSWORD=... OZKEY_KEY_ALIAS=ozkey OZKEY_KEY_PASSWORD=... ./gradlew :app:bundleRelease

Natija: app/build/outputs/bundle/release/app-release.aab
