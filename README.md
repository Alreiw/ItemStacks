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

## Examples

```text
/itemstack item additem minecraft:tnt 99
/itemstack item additem diamond 32
/itemstack item delitem minecraft:tnt
/is item status
```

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

## Примеры:

```text
/itemstack item additem minecraft:tnt 99
/itemstack item additem diamond 32
/itemstack item delitem minecraft:tnt
/is item status
```
