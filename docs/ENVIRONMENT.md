# Окружение разработки

Для сборки нужны JDK 25 и Gradle Wrapper. Запуск на Windows: .\dev.ps1 runClient. После чистого клонирования установите JDK 25 либо распакуйте официальный архив в .local/jdk-25-zulu/. Каталог клиента разработки: run/. Тестовые миры: build/run/.

| Инструмент | Версия и размещение | Получение |
|---|---|---|
| JDK | Azul Zulu OpenJDK 25.0.5.1, `.local/jdk-25-zulu/` | [Официальный архив](https://cdn.azul.com/zulu/bin/zulu25.38.201-ca-jdk25.0.5.1-win_x64.zip), SHA-256 `01c1c4cfe8c0e04a22a46d3cd1ddd18b9db9fb2a1b0a88ffd90e0aa57420845e` |
| Gradle | Wrapper 9.8.2, кэш в `.local/gradle/` | [Дистрибутив и контрольная сумма](https://services.gradle.org/distributions/gradle-9.8.2-bin.zip.sha256) |
| Blockbench | Portable 5.2.4, `.local/Blockbench_5.2.4_portable.exe` | [Релиз разработчика](https://github.com/JannisX11/blockbench/releases/tag/v5.2.4), SHA-256 `9cc9d6a0a1fdf0b6489cce543f370d26c67f1f4e6ae218e07d8624bdde7db4cd` |
| Loom, Loader, Fabric API | 1.19.7, 0.20.1, 0.169.0+26.3 | [Fabric Maven](https://maven.fabricmc.net/) |
| Diegesis | Fabric 1.0.0-beta.23, версия файла qnIybEs4 | [Сборка автора](https://modrinth.com/mod/diegesis-api/version/qnIybEs4) |
