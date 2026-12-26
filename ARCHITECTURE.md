# Архитектура проекта DnD Mod (NeoForge 1.21.1)

Этот справочник описывает ключевую структуру проекта и правила интеграции для ИИ-агентов. Все новые функции и исправления ошибок ДОЛЖНЫ использовать только описанные ниже пакеты, паттерны и классы.

---

## 1. Базовая информация о проекте
* **ID мода (Mod ID):** `dndmod`
* **Основной класс мода:** `com.dndmod.dndmod.DnDMod`
* **Базовый пакет Java:** `com.dndmod.dndmod`

---

## 2. Данные персонажа и Способности (Attachments)
В NeoForge 1.21.1 для сохранения данных игроков используется система **Attachments** (вместо старой системы Capabilities).

* **Класс привязки:** [CharacterCapability](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/capability/CharacterCapability.java)
* **Получение данных игрока:**
  ```java
  CharacterData data = CharacterCapability.getCharacterData(player);
  ```
* **Класс данных:** [CharacterData](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/character/CharacterData.java)
  * Проверка создания персонажа: `data.isCharacterCreated()` (возвращает `boolean`)
  * Работа с опытом (XP):
    * `data.getXp()` — получить текущий опыт
    * `data.setXp(int val)` — установить опыт
    * `data.addXp(int amount)` — добавить опыт
  * Работа с уровнями:
    * `data.getLevel()` — получить текущий уровень
    * `data.setLevel(int val)` — установить уровень

---

## 3. Сеть и Пакеты (Networking)
* **Пакет:** `com.dndmod.dndmod.network`
* **Регистрация обработчиков сетевых пакетов:** 
  Регистрируется через событие `RegisterPayloadHandlersEvent` в классе [ModNetworkEvents](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/network/ModNetworkEvents.java), который вызывает `ModNetwork.registerPayloads(event)`.
* **Синхронизация данных сервера с клиентом:**
  Отправка пакета синхронизации игроку:
  ```java
  PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
  ```

---

## 4. События и Регистрация (Events)
* Все слушатели событий NeoForge регистрируются с помощью аннотации `@EventBusSubscriber`:
  * Для игровых событий (например, смерть сущностей, вход в игру, команды):
    ```java
    @EventBusSubscriber(modid = DnDMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
    ```
  * Для событий инициализации мода (Setup, регистрация сетевых пакетов):
    ```java
    @EventBusSubscriber(modid = DnDMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    ```
* **Пакеты NeoForge для импорта событий:**
  * Событие смерти сущностей: `net.neoforged.neoforge.event.entity.living.LivingDeathEvent`
  * Регистрация команд: `net.neoforged.neoforge.event.RegisterCommandsEvent`
  * Вход игрока: `net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent`

---

## 5. Важные правила разработки
1. **Никакого Minecraft Forge:** Никогда не используйте импорты, начинающиеся с `net.minecraftforge`. Используйте только `net.neoforged`.
2. **Пакеты:** Пишите весь код строго в подпакетах `com.dndmod.dndmod`. Не создавайте пакеты `com.example.mod` или `com.example.mymod`.
3. **Сохранение метаданных:** Файл метаданных мода `neoforge.mods.toml` должен находиться в [src/main/resources/META-INF/neoforge.mods.toml](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/resources/META-INF/neoforge.mods.toml).

---

## 6. Блоки, Предметы, 3D-Модели и Анимации (Client & Assets Pipeline)
Проект использует **чистый NeoForge 1.21.1** без сторонних анимационных библиотек (без GeckoLib) и настроен на полную генерацию моделей, текстур и анимаций силами ИИ-оркестратора через скиллы в [`.agents/skills/`](file:///c:/Users/1/Desktop/java/dnd/.agents/skills).

* **Регистрация контента:**
  * **Блоки:** [ModBlocks](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/block/ModBlocks.java) + парный `BlockItem` в [ModItems](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/item/ModItems.java) + вкладки в [DnDMod](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/DnDMod.java).
  * **Сущности:** [ModEntities](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/entity/ModEntities.java) + атрибуты в `DnDMod.registerAttributes`.
  * **Клиентские рендереры, слои моделей и предикаты иконок:** [ClientModBusEvents](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/client/ClientModBusEvents.java).
* **Система иконок заклинаний и способностей:**
  * Универсальные предметы `ModItems.SPELL_SCROLL` и `ModItems.CLASS_ABILITY` меняют модель через `ItemProperties` (`dndmod:spell_id` и `dndmod:ability_id`) в `ClientModBusEvents.clientSetup`, сопоставляя float-предикаты с `overrides` в [spell_scroll.json](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/resources/assets/dndmod/models/item/spell_scroll.json) и [class_ability.json](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/resources/assets/dndmod/models/item/class_ability.json).
  * Пользовательские динамические PNG-иконки для кастомных заклинаний обрабатываются через [CustomIconRegistry](file:///c:/Users/1/Desktop/java/dnd/DNDproject/src/main/java/com/dndmod/dndmod/client/CustomIconRegistry.java).
* **Стандарты ресурсов Minecraft / NeoForge 1.21.1:**
  * `render_type` (`cutout`, `translucent`, `solid`) указывается непосредственно в JSON модели блока (`assets/dndmod/models/block/*.json`).
  * Таблицы добычи блоков размещаются строго в `data/dndmod/loot_table/blocks/*.json` (в 1.21.1 директория в единственном числе — `loot_table`).
  * Скелетные модели и ключевые анимации строятся на нативных `HierarchicalModel<T>`, `LayerDefinition`, `AnimationDefinition` (`CATMULLROM` / `LINEAR`) и `AnimationState`; анимации предметов в руках от 1-го и 3-го лица — через `IClientItemExtensions` (`RegisterClientExtensionsEvent`).
