package com.dndmod.dndmod.capability;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.CharacterData;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Привязывает {@link CharacterData} к каждому игроку через систему Attachment NeoForge.
 * Данные автоматически сохраняются в NBT и переживают перезагрузку мира.
 */
public class CharacterCapability {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DnDMod.MOD_ID);

    public static final Supplier<AttachmentType<CharacterData>> CHARACTER_DATA =
            ATTACHMENT_TYPES.register("character_data", () ->
                    AttachmentType.builder(CharacterData::new)
                            .serialize(new net.neoforged.neoforge.attachment.IAttachmentSerializer<net.minecraft.nbt.CompoundTag, CharacterData>() {
                                @Override
                                public CharacterData read(net.neoforged.neoforge.attachment.IAttachmentHolder holder, net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
                                    CharacterData data = new CharacterData();
                                    data.load(tag);
                                    return data;
                                }

                                @Override
                                public net.minecraft.nbt.CompoundTag write(CharacterData attachment, net.minecraft.core.HolderLookup.Provider provider) {
                                    return attachment.save();
                                }
                            })
                            .copyOnDeath()
                            .build()
            );

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }

    public static CharacterData getCharacterData(Player player) {
        return player.getData(CHARACTER_DATA.get());
    }
}
