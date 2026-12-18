## [EN]
# ItemStacks
<img src="https://github.com/Alreiw/ItemStacks/blob/main/ItemStacks.ico?raw=true" width="128" height="128" align="left" style="margin-right: 15px;" />

A powerful and lightweight Minecraft plugin designed to give server administrators complete control over item stack sizes. Break the vanilla limits and customize the maximum stack size for any item in the game, from 1 to 99.

**[Bug reports](https://github.com/Alreiw/ItemStacks/blob/main/issue.md)**

## Overview

**ItemStacks** allows you to modify the default stack size of items dynamically using the modern `DataComponentTypes` API. Whether you want to make blocks stack to 64, or limit certain items to a maximum of 16, this plugin handles it efficiently without causing server lag.

Built with cross-platform compatibility in mind, it supports **Paper**, **Bukkit**, **Folia**, **Spigot** and unverified version of **Fabric**.

## Features

- **Custom Stack Sizes:** Change the max stack size of any item between 1 and 99.
- **Dynamic Updates:** Items are automatically updated when players join, open inventories, pick up items, or click.
- **Multi-Language Support:** Comes with built-in English and Russian localization. Easily add your own languages.
- **Modern Command API:** Utilizes the Brigadier command system for advanced tab completion and argument validation.
- **Folia Compatible:** Fully supports Folia's regionized multithreading architecture.
- **Lightweight:** No unnecessary bloat, ensuring optimal server performance.

## Installation

1. Download the latest `.jar` file from the releases section (or build it yourself).
2. Drop the `.jar` file into your server's `plugins` folder.
3. Restart your server.
4. Configure your desired stack sizes in the `ItemStacks.yml` file.
5. Run `/itemstack reload` to apply changes without restarting.

## Commands & Permissions

All commands require Operator (OP) status by default.

**Build 0.2.2r:**
| Command | Description |
| :--- | :--- |
| `/itemstack help` | Displays the help menu and available commands. |
| `/itemstack reload` | Reloads the plugin configuration and language files. |
| `/itemstack item additem <item> <count>` | Sets the max stack size for a specific item. |
| `/itemstack item delitem <item>` | Removes the custom stack size for an item (resets to vanilla). |
| `/itemstack item status <item>` | Checks the current custom stack size of an item. |
| `/itemstack language <lang>` | Switches the plugin language (e.g., `en`, `ru`). |
| `/itemstack check` | The check last version. |

**Build 0.2.3r:**
| Command | Description |
| :--- | :--- |
| `/itemstack help` | Displays the help menu and available commands. |
| `/itemstack reload` | Reloads the plugin configuration and language files. |
| `/itemstack item add <item> <count>` | Sets the max stack size for a specific item. |
| `/itemstack item remove <item>` | Removes the custom stack size for an item (resets to vanilla). |
| `/itemstack item global <item> <count> {exceptions}` | Set a global value for all items.  |
| `/itemstack item status <item>` | Checks the current custom stack size of an item. |
| `/itemstack item reset` | Reset all settings |
| `/itemstack language <lang>` | Switches the plugin language (e.g., `en`, `ru`). |
| `/itemstack download language <lang>` | Download the languages |
| `/itemstack check` | The check last version. |
| `/itemstack gui` | Open the itemstacks settings gui |

## [RU]

# ItemStacks
<img src="https://github.com/Alreiw/ItemStacks/blob/main/ItemStacks.ico?raw=true" width="128" height="128" align="left" style="margin-right: 15px;" />

Мощный и лёгкий плагин для Minecraft, предназначенный для предоставления администраторам серверов полного контроля над размером стаков предметов. Забудьте об ограничениях ванильного Minecraft и настраивайте максимальный размер стака любого предмета в игре от 1 до 99.

**[Баг-репорты](https://github.com/Alreiw/ItemStacks/blob/main/issue.md)**

## Обзор

**ItemStacks** позволяет динамически изменять стандартный размер стака предметов с помощью современной системы API `DataComponentTypes`. Хотите, чтобы блоки складывались в стаки по 64 предмета, или ограничить размер стака определённых предметов до 16? Плагин эффективно справится с этой задачей без нагрузки на сервер.

Плагин разработан с учётом кроссплатформенной совместимости и поддерживает **Paper**, **Bukkit**, **Folia**, **Spigot**, а также непроверенную версию **Fabric**.

## Возможности

- **Настраиваемый размер стаков:** Изменяйте максимальный размер стака любого предмета от 1 до 99.
- **Динамическое обновление:** Предметы автоматически обновляются при входе игроков, открытии инвентаря, подборе предметов и нажатии на них.
- **Мультиязычность:** В комплект входят английская и русская локализации. Вы можете легко добавлять собственные языки.
- **Современная система команд:** Используется система команд Brigadier, обеспечивающая продвинутое автодополнение и проверку аргументов.
- **Совместимость с Folia:** Полная поддержка многопоточной архитектуры Folia с разделением на регионы.
- **Лёгкость:** Никаких лишних функций, обеспечивающих оптимальную производительность сервера.

## Установка

1. Скачайте последнюю версию `.jar` из раздела релизов (или соберите её самостоятельно).
2. Поместите `.jar` файл в папку `plugins` вашего сервера.
3. Перезапустите сервер.
4. Настройте желаемые размеры стаков в файле `ItemStacks.yml`.
5. Выполните команду `/itemstack reload`, чтобы применить изменения без перезапуска сервера.

## Команды и права

По умолчанию для выполнения всех команд необходим статус оператора (OP).

**Сборка 0.2.2r:**
| Команда | Описание |
| :--- | :--- |
| `/itemstack help` | Показывает справочное меню и список доступных команд. |
| `/itemstack reload` | Перезагружает конфигурацию плагина и файлы локализации. |
| `/itemstack item additem <item> <count>` | Устанавливает максимальный размер стака для указанного предмета. |
| `/itemstack item delitem <item>` | Удаляет пользовательский размер стака предмета (возвращает стандартный). |
| `/itemstack item status <item>` | Проверяет текущий пользовательский размер стака предмета. |
| `/itemstack language <lang>` | Изменяет язык плагина (например, `en`, `ru`). |
| `/itemstack check` | Проверяет наличие последней версии. |

**Сборка 0.2.3r:**
| Команда | Описание |
| :--- | :--- |
| `/itemstack help` | Показывает справочное меню и список доступных команд. |
| `/itemstack reload` | Перезагружает конфигурацию плагина и файлы локализации. |
| `/itemstack item add <item> <count>` | Устанавливает максимальный размер стака для указанного предмета. |
| `/itemstack item remove <item>` | Удаляет пользовательский размер стака предмета (возвращает стандартный). |
| `/itemstack item global <item> <count> {exceptions}` | Устанавливает глобальное значение для всех предметов. |
| `/itemstack item status <item>` | Проверяет текущий пользовательский размер стака предмета. |
| `/itemstack item reset` | Сбрасывает все настройки. |
| `/itemstack language <lang>` | Изменяет язык плагина (например, `en`, `ru`). |
| `/itemstack download language <lang>` | Скачивает файлы локализации. |
| `/itemstack check` | Проверяет наличие последней версии. |
| `/itemstack gui` | Открывает меню настроек ItemStacks. |

## [ZH]
# ItemStacks
<img src="https://github.com/Alreiw/ItemStacks/blob/main/ItemStacks.ico?raw=true" width="128" height="128" align="left" style="margin-right: 15px;" />

一个强大且轻量的 Minecraft 插件，旨在让服务器管理员完全控制物品堆叠数量。打破原版限制，自定义游戏中任何物品的最大堆叠数量，从 1 到 99。

**[错误报告](https://github.com/Alreiw/ItemStacks/blob/main/issue.md)**

## 概述

**ItemStacks** 使用现代的 `DataComponentTypes` API 动态修改物品的默认堆叠数量。无论你是想让方块堆叠到 64，还是将某些物品限制为最多 16，这个插件都能高效处理，不会造成服务器卡顿。

插件在设计上考虑了跨平台兼容性，支持 **Paper**、**Bukkit**、**Folia**、**Spigot** 以及未经验证的 **Fabric** 版本。

## 特性

- **自定义堆叠数量：** 将任何物品的最大堆叠数量更改为 1 到 99 之间的值。
- **动态更新：** 当玩家加入、打开背包、拾取物品或点击时，物品会自动更新。
- **多语言支持：** 内置英语和俄语本地化。你可以轻松添加自己的语言。
- **现代命令 API：** 使用 Brigadier 命令系统，提供高级的 Tab 补全和参数验证。
- **Folia 兼容：** 完全支持 Folia 的区域化多线程架构。
- **轻量：** 没有多余的功能，确保服务器的最佳性能。

## 安装

1. 从 releases 部分下载最新的 `.jar` 文件（或自行构建）。
2. 将 `.jar` 文件放入服务器的 `plugins` 文件夹。
3. 重启服务器。
4. 在 `ItemStacks.yml` 文件中配置所需的堆叠数量。
5. 运行 `/itemstack reload` 以在不重启的情况下应用更改。

## 命令与权限

默认情况下，所有命令都需要管理员（OP）权限。

**构建 0.2.2r：**
| 命令 | 描述 |
| :--- | :--- |
| `/itemstack help` | 显示帮助菜单和可用命令。 |
| `/itemstack reload` | 重新加载插件配置和语言文件。 |
| `/itemstack item additem <item> <count>` | 设置特定物品的最大堆叠数量。 |
| `/itemstack item delitem <item>` | 移除物品的自定义堆叠数量（重置为原版）。 |
| `/itemstack item status <item>` | 检查物品当前的自定义堆叠数量。 |
| `/itemstack language <lang>` | 切换插件语言（例如 `en`、`ru`）。 |
| `/itemstack check` | 检查最新版本。 |

**构建 0.2.3r：**
| 命令 | 描述 |
| :--- | :--- |
| `/itemstack help` | 显示帮助菜单和可用命令。 |
| `/itemstack reload` | 重新加载插件配置和语言文件。 |
| `/itemstack item add <item> <count>` | 设置特定物品的最大堆叠数量。 |
| `/itemstack item remove <item>` | 移除物品的自定义堆叠数量（重置为原版）。 |
| `/itemstack item global <item> <count> {exceptions}` | 为所有物品设置全局值。 |
| `/itemstack item status <item>` | 检查物品当前的自定义堆叠数量。 |
| `/itemstack item reset` | 重置所有设置。 |
| `/itemstack language <lang>` | 切换插件语言（例如 `en`、`ru`）。 |
| `/itemstack download language <lang>` | 下载语言文件。 |
| `/itemstack check` | 检查最新版本。 |
| `/itemstack gui` | 打开 ItemStacks 设置界面。 |

## [ES]
# ItemStacks
<img src="https://github.com/Alreiw/ItemStacks/blob/main/ItemStacks.ico?raw=true" width="128" height="128" align="left" style="margin-right: 15px;" />

Un potente y ligero plugin de Minecraft diseñado para dar a los administradores del servidor control total sobre el tamaño de los stacks de objetos. Rompe los límites de la vanilla y personaliza el tamaño máximo de stack de cualquier objeto del juego, de 1 a 99.

**[Reportes de errores](https://github.com/Alreiw/ItemStacks/blob/main/issue.md)**

## Descripción general

**ItemStacks** permite modificar dinámicamente el tamaño de stack predeterminado de los objetos mediante la moderna API `DataComponentTypes`. Ya sea que quieras que los bloques se apilen hasta 64, o limitar ciertos objetos a un máximo de 16, este plugin lo maneja de manera eficiente sin causar lag en el servidor.

Diseñado pensando en la compatibilidad multiplataforma, es compatible con **Paper**, **Bukkit**, **Folia**, **Spigot** y una versión no verificada de **Fabric**.

## Características

- **Tamaños de stack personalizados:** Cambia el tamaño máximo de stack de cualquier objeto entre 1 y 99.
- **Actualizaciones dinámicas:** Los objetos se actualizan automáticamente cuando los jugadores se unen, abren inventarios, recogen objetos o hacen clic.
- **Soporte multilenguaje:** Incluye localización integrada en inglés y ruso. Agrega fácilmente tus propios idiomas.
- **API de comandos moderna:** Utiliza el sistema de comandos Brigadier para autocompletado avanzado y validación de argumentos.
- **Compatible con Folia:** Soporta completamente la arquitectura de multithreading regionalizada de Folia.
- **Ligero:** Sin exceso innecesario, asegurando el rendimiento óptimo del servidor.

## Instalación

1. Descarga el archivo `.jar` más reciente de la sección de releases (o compílalo tú mismo).
2. Coloca el archivo `.jar` en la carpeta `plugins` de tu servidor.
3. Reinicia tu servidor.
4. Configura los tamaños de stack deseados en el archivo `ItemStacks.yml`.
5. Ejecuta `/itemstack reload` para aplicar los cambios sin reiniciar.

## Comandos y permisos

Todos los comandos requieren el estado de Operador (OP) por defecto.

**Build 0.2.2r:**
| Comando | Descripción |
| :--- | :--- |
| `/itemstack help` | Muestra el menú de ayuda y los comandos disponibles. |
| `/itemstack reload` | Recarga la configuración del plugin y los archivos de idioma. |
| `/itemstack item additem <item> <count>` | Establece el tamaño máximo de stack para un objeto específico. |
| `/itemstack item delitem <item>` | Elimina el tamaño de stack personalizado de un objeto (lo restablece a vanilla). |
| `/itemstack item status <item>` | Comprueba el tamaño de stack personalizado actual de un objeto. |
| `/itemstack language <lang>` | Cambia el idioma del plugin (por ejemplo, `en`, `ru`). |
| `/itemstack check` | Comprueba la última versión. |

**Build 0.2.3r:**
| Comando | Descripción |
| :--- | :--- |
| `/itemstack help` | Muestra el menú de ayuda y los comandos disponibles. |
| `/itemstack reload` | Recarga la configuración del plugin y los archivos de idioma. |
| `/itemstack item add <item> <count>` | Establece el tamaño máximo de stack para un objeto específico. |
| `/itemstack item remove <item>` | Elimina el tamaño de stack personalizado de un objeto (lo restablece a vanilla). |
| `/itemstack item global <item> <count> {exceptions}` | Establece un valor global para todos los objetos. |
| `/itemstack item status <item>` | Comprueba el tamaño de stack personalizado actual de un objeto. |
| `/itemstack item reset` | Restablece toda la configuración. |
| `/itemstack language <lang>` | Cambia el idioma del plugin (por ejemplo, `en`, `ru`). |
| `/itemstack download language <lang>` | Descarga los archivos de idioma. |
| `/itemstack check` | Comprueba la última versión. |
| `/itemstack gui` | Abre la interfaz de configuración de ItemStacks. |

## [DE]
# ItemStacks
<img src="https://github.com/Alreiw/ItemStacks/blob/main/ItemStacks.ico?raw=true" width="128" height="128" align="left" style="margin-right: 15px;" />

Ein leistungsstarkes und leichtgewichtiges Minecraft-Plugin, das Serveradministratoren die vollständige Kontrolle über die Stapelgrößen von Gegenständen gibt. Durchbreche die Vanilla-Grenzen und passe die maximale Stapelgröße für jeden Gegenstand im Spiel von 1 bis 99 an.

**[Fehlerberichte](https://github.com/Alreiw/ItemStacks/blob/main/issue.md)**

## Überblick

**ItemStacks** ermöglicht es, die Standard-Stapelgröße von Gegenständen dynamisch über die moderne `DataComponentTypes`-API zu ändern. Egal, ob du Blöcke bis 64 stapeln oder bestimmte Gegenstände auf maximal 16 begrenzen möchtest – dieses Plugin erledigt das effizient, ohne Server-Lag zu verursachen.

Mit Blick auf plattformübergreifende Kompatibilität entwickelt, unterstützt es **Paper**, **Bukkit**, **Folia**, **Spigot** und eine unverifizierte Version von **Fabric**.

## Funktionen

- **Benutzerdefinierte Stapelgrößen:** Ändere die maximale Stapelgröße jedes Gegenstands zwischen 1 und 99.
- **Dynamische Aktualisierungen:** Gegenstände werden automatisch aktualisiert, wenn Spieler beitreten, Inventare öffnen, Gegenstände aufheben oder klicken.
- **Mehrsprachige Unterstützung:** Enthält integrierte englische und russische Lokalisierung. Füge einfach deine eigenen Sprachen hinzu.
- **Moderne Command-API:** Nutzt das Brigadier-Befehlssystem für erweiterte Tab-Vervollständigung und Argumentvalidierung.
- **Folia-kompatibel:** Unterstützt vollständig die regionalisierte Multithreading-Architektur von Folia.
- **Leichtgewichtig:** Kein unnötiger Ballast, was eine optimale Serverleistung gewährleistet.

## Installation

1. Lade die neueste `.jar`-Datei aus dem Releases-Bereich herunter (oder baue sie selbst).
2. Lege die `.jar`-Datei in den `plugins`-Ordner deines Servers.
3. Starte deinen Server neu.
4. Konfiguriere die gewünschten Stapelgrößen in der Datei `ItemStacks.yml`.
5. Führe `/itemstack reload` aus, um Änderungen ohne Neustart anzuwenden.

## Befehle & Berechtigungen

Alle Befehle erfordern standardmäßig den Operator-Status (OP).

**Build 0.2.2r:**
| Befehl | Beschreibung |
| :--- | :--- |
| `/itemstack help` | Zeigt das Hilfemenü und die verfügbaren Befehle an. |
| `/itemstack reload` | Lädt die Plugin-Konfiguration und Sprachdateien neu. |
| `/itemstack item additem <item> <count>` | Legt die maximale Stapelgröße für einen bestimmten Gegenstand fest. |
| `/itemstack item delitem <item>` | Entfernt die benutzerdefinierte Stapelgröße für einen Gegenstand (setzt auf Vanilla zurück). |
| `/itemstack item status <item>` | Prüft die aktuelle benutzerdefinierte Stapelgröße eines Gegenstands. |
| `/itemstack language <lang>` | Wechselt die Plugin-Sprache (z. B. `en`, `ru`). |
| `/itemstack check` | Prüft die letzte Version. |

**Build 0.2.3r:**
| Befehl | Beschreibung |
| :--- | :--- |
| `/itemstack help` | Zeigt das Hilfemenü und die verfügbaren Befehle an. |
| `/itemstack reload` | Lädt die Plugin-Konfiguration und Sprachdateien neu. |
| `/itemstack item add <item> <count>` | Legt die maximale Stapelgröße für einen bestimmten Gegenstand fest. |
| `/itemstack item remove <item>` | Entfernt die benutzerdefinierte Stapelgröße für einen Gegenstand (setzt auf Vanilla zurück). |
| `/itemstack item global <item> <count> {exceptions}` | Setzt einen globalen Wert für alle Gegenstände. |
| `/itemstack item status <item>` | Prüft die aktuelle benutzerdefinierte Stapelgröße eines Gegenstands. |
| `/itemstack item reset` | Setzt alle Einstellungen zurück. |
| `/itemstack language <lang>` | Wechselt die Plugin-Sprache (z. B. `en`, `ru`). |
| `/itemstack download language <lang>` | Lädt die Sprachdateien herunter. |
| `/itemstack check` | Prüft die letzte Version. |
| `/itemstack gui` | Öffnet die ItemStacks-Einstellungsoberfläche. |
