package com.dndmod.dndmod.network;

import com.dndmod.dndmod.network.packet.CharacterCreationPacket;
import com.dndmod.dndmod.network.packet.LevelUpPacket;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Регистрация всех сетевых пакетов мода.
 */
public class ModNetwork {

    public static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("dndmod").versioned("1.0");

        // Клиент → Сервер: создание персонажа
        registrar.playToServer(
                CharacterCreationPacket.TYPE,
                CharacterCreationPacket.CODEC,
                CharacterCreationPacket::handle
        );

        // Клиент → Сервер: повышение уровня
        registrar.playToServer(
                LevelUpPacket.TYPE,
                LevelUpPacket.CODEC,
                LevelUpPacket::handle
        );

        // Клиент → Сервер: предварительный бросок куба ХП внутри окна повышения уровня
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.RollLevelUpHpPacket.TYPE,
                com.dndmod.dndmod.network.packet.RollLevelUpHpPacket.CODEC,
                com.dndmod.dndmod.network.packet.RollLevelUpHpPacket::handle
        );

        // Клиент → Сервер: запрос на посадку (сидение)
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.SitRequestPacket.TYPE,
                com.dndmod.dndmod.network.packet.SitRequestPacket.CODEC,
                com.dndmod.dndmod.network.packet.SitRequestPacket::handle
        );

        // Клиент → Сервер: выход из Газообразной формы (двойной шифт)
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.RevertGaseousFormPacket.TYPE,
                com.dndmod.dndmod.network.packet.RevertGaseousFormPacket.CODEC,
                com.dndmod.dndmod.network.packet.RevertGaseousFormPacket::handle
        );

        // Клиент → Сервер: анализ существа
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.AnalyzeMobPacket.TYPE,
                com.dndmod.dndmod.network.packet.AnalyzeMobPacket.CODEC,
                com.dndmod.dndmod.network.packet.AnalyzeMobPacket::handle
        );

        // Клиент → Сервер: применение ASI
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.ApplyASIPacket.TYPE,
                com.dndmod.dndmod.network.packet.ApplyASIPacket.CODEC,
                com.dndmod.dndmod.network.packet.ApplyASIPacket::handle
        );

        // Клиент → Сервер: следующий бросок спасброска от смерти
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.DeathSaveNextRollPacket.TYPE,
                com.dndmod.dndmod.network.packet.DeathSaveNextRollPacket.CODEC,
                com.dndmod.dndmod.network.packet.DeathSaveNextRollPacket::handle
        );

        // Клиент → Сервер: смена раскладки инвентаря
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.SwapHotbarPacket.TYPE,
                com.dndmod.dndmod.network.packet.SwapHotbarPacket.CODEC,
                com.dndmod.dndmod.network.packet.SwapHotbarPacket::handle
        );

        // Клиент → Сервер: произнесение заклинания
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.CastSpellPacket.TYPE,
                com.dndmod.dndmod.network.packet.CastSpellPacket.CODEC,
                com.dndmod.dndmod.network.packet.CastSpellPacket::handle
        );

        // Клиент → Сервер: сохранение порядка и включения реакций
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.UpdateReactionSettingsPacket.TYPE,
                com.dndmod.dndmod.network.packet.UpdateReactionSettingsPacket.CODEC,
                com.dndmod.dndmod.network.packet.UpdateReactionSettingsPacket::handle
        );

        // Клиент → Сервер: обновление ячейки раскладки хотбара
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.UpdateLayoutSlotPacket.TYPE,
                com.dndmod.dndmod.network.packet.UpdateLayoutSlotPacket.CODEC,
                com.dndmod.dndmod.network.packet.UpdateLayoutSlotPacket::handle
        );

        // Клиент → Сервер: использование боевого приема
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.ExecuteManeuverPacket.TYPE,
                com.dndmod.dndmod.network.packet.ExecuteManeuverPacket.CODEC,
                com.dndmod.dndmod.network.packet.ExecuteManeuverPacket::handle
        );

        // Клиент → Сервер: добавление маркера на карту следопыта
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.AddRangerMarkerPacket.TYPE,
                com.dndmod.dndmod.network.packet.AddRangerMarkerPacket.CODEC,
                com.dndmod.dndmod.network.packet.AddRangerMarkerPacket::handle
        );

        // Клиент → Сервер: атака в диком облике
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.WildShapeAttackPacket.TYPE,
                com.dndmod.dndmod.network.packet.WildShapeAttackPacket.CODEC,
                com.dndmod.dndmod.network.packet.WildShapeAttackPacket::handle
        );

        // Клиент → Сервер: заряд взрыва крипера
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.CreeperSwellPacket.TYPE,
                com.dndmod.dndmod.network.packet.CreeperSwellPacket.CODEC,
                com.dndmod.dndmod.network.packet.CreeperSwellPacket::handle
        );

        // Клиент → Сервер: изучение заклинания в креативе
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.LearnCreativeSpellPacket.TYPE,
                com.dndmod.dndmod.network.packet.LearnCreativeSpellPacket.CODEC,
                com.dndmod.dndmod.network.packet.LearnCreativeSpellPacket::handle
        );

        // Клиент → Сервер: запрос прыжка Бриза
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.BreezeJumpRequestPacket.TYPE,
                com.dndmod.dndmod.network.packet.BreezeJumpRequestPacket.CODEC,
                com.dndmod.dndmod.network.packet.BreezeJumpRequestPacket::handle
        );

        // Сервер → Клиент: синхронизация Z и C раскладок
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncHotbarsPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncHotbarsPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncHotbarsPacket::handle
        );

        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket::handle
        );

        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket::handle
        );

        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket::handle
        );

        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket::handle
        );

        // Сервер → Клиент: синхронизация магического щита волшебника
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncArcaneWardPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncArcaneWardPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncArcaneWardPacket::handle
        );

        // Сервер → Клиент: синхронизация атаки стража
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket::handle
        );

        // Сервер → Клиент: синхронизация данных
        registrar.playToClient(
                SyncCharacterPacket.TYPE,
                SyncCharacterPacket.CODEC,
                SyncCharacterPacket::handle
        );

        // Сервер → Клиент: разблокировка обучения
        registrar.playToClient(
                SyncTutorialUnlockPacket.TYPE,
                SyncTutorialUnlockPacket.CODEC,
                SyncTutorialUnlockPacket::handle
        );

        // Сервер → Клиент: вылетающее число урона
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket.TYPE,
                com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket.CODEC,
                com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket::handle
        );

        // Сервер → Клиент: вылетающий знак вопроса над мобом при успешном скрытии
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket.TYPE,
                com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket.CODEC,
                com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket::handle
        );

        // Сервер → Клиент: журнал боев
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.CombatLogPacket.TYPE,
                com.dndmod.dndmod.network.packet.CombatLogPacket.CODEC,
                com.dndmod.dndmod.network.packet.CombatLogPacket::handle
        );

        // Сервер → Клиент: спасброски от смерти
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.DeathSavePacket.TYPE,
                com.dndmod.dndmod.network.packet.DeathSavePacket.CODEC,
                com.dndmod.dndmod.network.packet.DeathSavePacket::handle
        );

        // Сервер → Клиент: синхронизация кэша раскладки 0
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncLayout0CachePacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncLayout0CachePacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncLayout0CachePacket::handle
        );

        // Сервер → Клиент: синхронизация перезарядок табов
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket::handle
        );

        // Сервер → Клиент: начало взлома сундука
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.StartLockpickPacket.TYPE,
                com.dndmod.dndmod.network.packet.StartLockpickPacket.CODEC,
                com.dndmod.dndmod.network.packet.StartLockpickPacket::handle
        );

        // Клиент → Сервер: завершение взлома сундука
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.FinishLockpickPacket.TYPE,
                com.dndmod.dndmod.network.packet.FinishLockpickPacket.CODEC,
                com.dndmod.dndmod.network.packet.FinishLockpickPacket::handle
        );

        // Сервер → Клиент: начало удачи (копание руды)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.StartFortunePacket.TYPE,
                com.dndmod.dndmod.network.packet.StartFortunePacket.CODEC,
                com.dndmod.dndmod.network.packet.StartFortunePacket::handle
        );

        // Клиент → Сервер: запрос следующего броска удачи
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.RequestNextFortuneRollPacket.TYPE,
                com.dndmod.dndmod.network.packet.RequestNextFortuneRollPacket.CODEC,
                com.dndmod.dndmod.network.packet.RequestNextFortuneRollPacket::handle
        );

        // Сервер → Клиент: синхронизация следующего броска удачи
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncNextFortuneRollPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncNextFortuneRollPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncNextFortuneRollPacket::handle
        );

        // Клиент → Сервер: завершение удачи и выдача ресурсов
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.FinishFortunePacket.TYPE,
                com.dndmod.dndmod.network.packet.FinishFortunePacket.CODEC,
                com.dndmod.dndmod.network.packet.FinishFortunePacket::handle
        );

        // Клиент → Сервер: атака левой рукой
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.OffhandAttackPacket.TYPE,
                com.dndmod.dndmod.network.packet.OffhandAttackPacket.CODEC,
                com.dndmod.dndmod.network.packet.OffhandAttackPacket::handle
        );

        // Клиент → Сервер: синхронизация выбранного уровня ячейки
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.SyncSelectedSpellSlotLevelPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncSelectedSpellSlotLevelPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncSelectedSpellSlotLevelPacket::handle
        );

        // Клиент → Сервер: синхронизация атаки правой рукой для кулдауна
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.SyncAttackPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncAttackPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncAttackPacket::handle
        );

        // Сервер → Клиент: синхронизация кулдауна левой руки
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncOffhandCooldownPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncOffhandCooldownPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncOffhandCooldownPacket::handle
        );

        // Сервер → Клиент: синхронизация тиков уязвимостей
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket::handle
        );

        // Сервер → Клиент: синхронизация типа сопротивления
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket::handle
        );

        // Сервер → Клиент: синхронизация броска атаки
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncAttackRollPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncAttackRollPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncAttackRollPacket::handle
        );

        // Сервер → Клиент: синхронизация спасброска
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncSavingThrowPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncSavingThrowPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncSavingThrowPacket::handle
        );

        // Сервер → Клиент: синхронизация концентрации (Hunter's Mark и т.д.)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncConcentrationPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncConcentrationPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncConcentrationPacket::handle
        );

        // Сервер → Клиент: синхронизация хп кристалла
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCrystalHpPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCrystalHpPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCrystalHpPacket::handle
        );

        // Сервер → Клиент: синхронизация DND оповещений
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncNotificationPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncNotificationPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncNotificationPacket::handle
        );

        // Сервер → Клиент: синхронизация исследованных чанков
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncExploredChunksPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncExploredChunksPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncExploredChunksPacket::handle
        );

        // Сервер → Клиент: плавная анимация переключения сознания клона
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCloneTransitionPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCloneTransitionPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCloneTransitionPacket::handle
        );

        // Сервер → Клиент: синхронизация контроля клона и здоровья физического тела
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCloneControlPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCloneControlPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCloneControlPacket::handle
        );

        // Сервер → Клиент: синхронизация анимации ног клона при спавне
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCloneAnimationPacket::handle
        );

        // Сервер → Клиент: синхронизация пользовательских JSON-заклинаний
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCustomSpellsPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCustomSpellsPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCustomSpellsPacket::handle
        );

        // Сервер → Клиент: доступность редактора способностей (dndAbilityEditor)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncEditorAccessPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncEditorAccessPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncEditorAccessPacket::handle
        );

        // Клиент → Сервер: сохранение пользовательского JSON-заклинания
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.SaveCustomSpellPacket.TYPE,
                com.dndmod.dndmod.network.packet.SaveCustomSpellPacket.CODEC,
                com.dndmod.dndmod.network.packet.SaveCustomSpellPacket::handle
        );

        // Клиент → Сервер: удаление пользовательского JSON-заклинания
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.DeleteCustomSpellPacket.TYPE,
                com.dndmod.dndmod.network.packet.DeleteCustomSpellPacket.CODEC,
                com.dndmod.dndmod.network.packet.DeleteCustomSpellPacket::handle
        );

        // Клиент → Сервер: мгновенная выдача тестируемой способности в слот C или Z
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.EquipTestAbilityPacket.TYPE,
                com.dndmod.dndmod.network.packet.EquipTestAbilityPacket.CODEC,
                com.dndmod.dndmod.network.packet.EquipTestAbilityPacket::handle
        );

        // Клиент → Сервер: загрузка/удаление пользовательского аудиофайла (.ogg / .wav)
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.UploadCustomSoundPacket.TYPE,
                com.dndmod.dndmod.network.packet.UploadCustomSoundPacket.CODEC,
                com.dndmod.dndmod.network.packet.UploadCustomSoundPacket::handle
        );

        // Сервер → Клиент: синхронизация пользовательских аудиофайлов (.ogg / .wav)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCustomSoundPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCustomSoundPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCustomSoundPacket::handle
        );

        // Сервер → Клиент: воспроизведение пользовательского звука через OpenAL + DSP
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.PlayCustomSoundPacket.TYPE,
                com.dndmod.dndmod.network.packet.PlayCustomSoundPacket.CODEC,
                com.dndmod.dndmod.network.packet.PlayCustomSoundPacket::handle
        );

        // Сервер → Клиент: синхронизация эффекта Короны безумия (длительность + заклинатель)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket::handle
        );

        // Сервер → Клиент: актуальное ХП (текущее/макс/временное) проанализированной подзорной трубой цели
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncAnalyzedTargetHpPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncAnalyzedTargetHpPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncAnalyzedTargetHpPacket::handle
        );

        // Клиент → Сервер: нажатие пробела для выхода из Опутан / подъёма из Распластан
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.ConditionEscapePacket.TYPE,
                com.dndmod.dndmod.network.packet.ConditionEscapePacket.CODEC,
                com.dndmod.dndmod.network.packet.ConditionEscapePacket::handle
        );

        // Сервер → Клиент: синхронизация визуала паутины на ногах и позы «лёжа» для Распластан
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncConditionVisualPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncConditionVisualPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncConditionVisualPacket::handle
        );

        // Сервер → Клиент: мировой режим генерации характеристик/ХП и серверный пул бросков 4к6
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncWorldRulesPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncWorldRulesPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncWorldRulesPacket::handle
        );

        // Клиент → Сервер: фиксация мирового режима хостом и запрос броска 4к6
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.WorldRulesActionPacket.TYPE,
                com.dndmod.dndmod.network.packet.WorldRulesActionPacket.CODEC,
                com.dndmod.dndmod.network.packet.WorldRulesActionPacket::handle
        );

        // Клиент → Сервер: запрос на изучение/опознавание предмета (удержание W)
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.IdentifyItemPacket.TYPE,
                com.dndmod.dndmod.network.packet.IdentifyItemPacket.CODEC,
                com.dndmod.dndmod.network.packet.IdentifyItemPacket::handle
        );

        // Сервер → Клиент: синхронизация кулдауна повторного изучения предмета
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncItemIdCooldownPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncItemIdCooldownPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncItemIdCooldownPacket::handle
        );

        // Сервер → Клиент: отображение результата броска опознавания предмета
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket::handle
        );

        // Сервер → Клиент: единый 3D-визуал броска кубов на HUD (атаки, проверки, спасброски, доп. кубы)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncDiceRollPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncDiceRollPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncDiceRollPacket::handle
        );

        // Сервер → Клиент: готовность скрытой атаки плута для смены хвата от первого лица
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncSneakAttackReadyPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncSneakAttackReadyPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncSneakAttackReadyPacket::handle
        );

        // Сервер → Клиент: синхронизация источника страха для состояния Испуган у игрока
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncFearSourcePacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncFearSourcePacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncFearSourcePacket::handle
        );

        // Сервер → Клиент: синхронизация камеры и чувств для «Животных чувств» (Beast Sense)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncBeastSensePacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncBeastSensePacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncBeastSensePacket::handle
        );

        // Клиент → Сервер: добор изумрудов/кусочков из Кошеля при Shift-клике по сделке торговца
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.MerchantPursePayPacket.TYPE,
                com.dndmod.dndmod.network.packet.MerchantPursePayPacket.CODEC,
                com.dndmod.dndmod.network.packet.MerchantPursePayPacket::handle
        );

        // Сервер → Клиент: синхронизация превью продажи и красного креста в окне торговца
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncMerchantSalePreviewPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncMerchantSalePreviewPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncMerchantSalePreviewPacket::handle
        );

        // Сервер → Клиент: переключение режима управления «Волшебной рукой»
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncMageHandControlPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncMageHandControlPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncMageHandControlPacket::handle
        );

        // Клиент → Сервер: полётное управление и действия «Волшебной руки»
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.MageHandControlPacket.TYPE,
                com.dndmod.dndmod.network.packet.MageHandControlPacket.CODEC,
                com.dndmod.dndmod.network.packet.MageHandControlPacket::handle
        );

        // Сервер → Клиент: синхронизация бесшовного режима «Фальшивого двойника» (Mislead)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncMisleadBodyPacket::handle
        );

        // Клиент → Сервер: управление невидимым телом в режиме «Фальшивого двойника» (Mislead)
        registrar.playToServer(
                com.dndmod.dndmod.network.packet.MisleadBodyControlPacket.TYPE,
                com.dndmod.dndmod.network.packet.MisleadBodyControlPacket.CODEC,
                com.dndmod.dndmod.network.packet.MisleadBodyControlPacket::handle
        );

        // Сервер → Клиент: синхронизация размягчённых блоков («Малая алхимия» волшебника)
        registrar.playToClient(
                com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket.TYPE,
                com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket.CODEC,
                com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket::handle
        );
    }
}
