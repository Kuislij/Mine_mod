# Выбор платформы

Срез на 10 декабря 2026 года. Все восемь строк — стабильные версии игры. 26.4 вышла 8 декабря, а 26.4.1-rc-1 помечена как кандидат. В таблице F означает Fabric, N — NeoForge. Ссылки ведут к конкретным файлам, включая бета-релизы Diegesis. Тире означает, что при проверке списка файлов этого проекта подходящий файл не найден.

| Minecraft | Сборка NeoForge из Maven | Diegesis | Hands-On Delight | Farmer’s Delight, оригинал | FD Refabricated |
|---|---|---|---|---|---|
| 26.4 | 26.4.0.4-beta | — | — | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/FFcgfh80) |
| 26.3 | 26.3.0.119 | [F](https://modrinth.com/mod/diegesis-api/version/qnIybEs4), [N](https://modrinth.com/mod/diegesis-api/version/UFBbbdTi) | [F](https://modrinth.com/mod/handson-delight/version/Oy9PJaZH) | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/pHFuMCEs) |
| 26.2 | 26.2.0.95 | [F](https://modrinth.com/mod/diegesis-api/version/ednYYpnr), [N](https://modrinth.com/mod/diegesis-api/version/iweFOKkj) | [F](https://modrinth.com/mod/handson-delight/version/V23va6Zx) | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/J6sAZl6u) |
| 26.1.2 | 26.1.2.130 | [F](https://modrinth.com/mod/diegesis-api/version/k83hEmzk), [N](https://modrinth.com/mod/diegesis-api/version/I6LNp1PC) | [F](https://modrinth.com/mod/handson-delight/version/cdPITEje) | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/4F2PeKzg) |
| 26.1.1 | 26.1.1.15-beta | — | — | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/4F2PeKzg) |
| 26.1 | 26.1.0.19-beta | — | — | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/4F2PeKzg) |
| 1.21.11 | 21.11.48 | [F](https://modrinth.com/mod/diegesis-api/version/SUST3klb), [N](https://modrinth.com/mod/diegesis-api/version/eGrlPjf9) | [F](https://modrinth.com/mod/handson-delight/version/WHApNUlS) | — | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/z70iEKnH) |
| 1.21.1 | 21.1.268 | [F](https://modrinth.com/mod/diegesis-api/version/FuEH298N), [N](https://modrinth.com/mod/diegesis-api/version/iUeWkNu1) | [F](https://modrinth.com/mod/handson-delight/version/dkiEcUyV), [N](https://modrinth.com/mod/handson-delight/version/z5FSufgp) | [N](https://modrinth.com/mod/farmers-delight/version/XTVZDOol) | [F](https://modrinth.com/mod/farmers-delight-refabricated/version/wbVXT4Ua) |

В Fabric Meta присутствуют все перечисленные версии игры. Выбрана **26.3 Fabric**. Это самая свежая строка с одновременно опубликованными Diegesis, Hands-On Delight и Farmer’s Delight Refabricated. На NeoForge 26.3 доступны Occultism и Theurgy. На NeoForge 1.21.1 заметно больше магических кандидатов, включая Hexerei, Ars Nouveau и Iron’s Spells. Оба варианта имеют цену для приоритета этой итерации — современной игровой основы с перспективой общей кулинарной среды. Официальная Botania заканчивается на 1.20.1. Выбор Forge 1.20.1 давал бы её интеграцию ценой перехода на более старое поколение игры. Quilt отдельно не проверялся в игре.

Для воспроизведения выбора смотреть поля `game_versions`, `loaders` и `version_type` именно у версии файла. Версия игры в профиле проекта может относиться к другому загрузчику. Для 26.1 и 26.1.1 проверены списки игр в релизах базовых модов. Поиск будущего порта начинаем с наличия релиза движка, после чего отдельно проверяем загрузку сцен и серверный цикл.

[Mojang — манифест](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) · [Fabric Meta](https://meta.fabricmc.net/v2/versions/game) · [Maven NeoForged](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml) · [Diegesis на CurseForge](https://www.curseforge.com/minecraft/mc-mods/diegesis) · [Hands-On Delight на CurseForge](https://www.curseforge.com/minecraft/mc-mods/hands-on-delight)
