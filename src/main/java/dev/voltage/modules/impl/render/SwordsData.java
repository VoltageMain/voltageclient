package dev.voltage.modules.impl.render;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

public final class SwordsData {
   public static final List<SwordsData.SwordEntry> ALL = List.of(
      entry("Pheonix Grace", "swords/textures/item/pheonix_grace.png", "swords/previews/pheonixgrace.png"),
      entry("Abominable Great Saber", "swords/textures/item/abominable_greatsaber.png", "swords/previews/abominablegreatsaber.png"),
      entry("Abominable Blade", "swords/textures/item/abominable_blade.png", "swords/previews/abominableblade.png"),
      entry("Abominable Scythe", "swords/textures/item/abominable_scythe.png", "swords/previews/abominablescythe.png"),
      entry("Acidic Cleaver", "swords/textures/item/aciddemon.png", "swords/previews/aciddemon.png"),
      entry("Amethyst Shuriken", "swords/textures/item/amethyst_shuriken.png", "swords/previews/amethyst_shuriken.png"),
      entry("Ancient Royal Great Sword", "swords/textures/item/ancient_royal_greatsword.png", "swords/previews/ancient_royal_great_sword.png"),
      entry("Aquatic Sacred Blade", "swords/textures/item/aquantic_sacret_blade.png", "swords/previews/aquantic_sacred_blade.png"),
      entry("Ocean's Rage", "swords/textures/item/aquantic_trident.png", "swords/previews/aquantictrident.png"),
      entry("Ashura's Blade", "swords/textures/item/ashurasblade.png", "swords/previews/ashura_blade.png"),
      entry("Blood Edge", "swords/textures/item/blood_edge.png", "swords/previews/bloodedge.png"),
      entry("Bloody Death", "swords/textures/item/bloodydeath.png", "swords/previews/bloodydeath.png"),
      entry("Carian Knight's Sword", "swords/textures/item/carian_sword.png", "swords/previews/cariansword.png"),
      entry("Chrono Blade", "swords/textures/item/chrono_blade.png", "swords/previews/chrono_blade.png"),
      entry("Corrupted Mythic Blade", "swords/textures/item/corrupted_mythic_blade.png", "swords/previews/corruptedmythicblade.png"),
      entry("Creation Splitter", "swords/textures/item/creationsplitter.png", "swords/previews/creationsplitter.png"),
      entry("Crescent Rose", "swords/textures/item/crescent_rose.png", "swords/previews/crescentrose.png"),
      entry("Cyber Katana", "swords/textures/item/cyberkatana.png", "swords/previews/cyberkatana.png"),
      entry("Cyber Mantis Blade", "swords/textures/item/cyber_mantis_blade.png", "swords/previews/cybermantisblade.png"),
      entry("Cybernetic Katana", "swords/textures/item/cybernetic_katana.png", "swords/previews/cybernetickatana.png"),
      entry("Cybernetic Knife", "swords/textures/item/cybernetic_knife.png", "swords/previews/cyberneticknife.png"),
      entry("Cybernetic Chainsaw Blade", "swords/textures/item/cybernetic_sawblade.png", "swords/previews/cyberneticsawblade.png"),
      entry("Cyber Sword", "swords/textures/item/cyber_sword.png", "swords/previews/cybersword.png"),
      entry("Dainsleif", "swords/textures/item/dainsleif.png", "swords/previews/dainsleif.png"),
      entry("Dark Blade", "swords/textures/item/dark_blade.png", "swords/previews/dark_blade.png"),
      entry("Dark Cleaver", "swords/textures/item/dark_cleaver.png", "swords/previews/dark_cleaver.png"),
      entry("Death Knight's Dagger", "swords/textures/item/death_knight_dagger.png", "swords/previews/death_knight_dagger.png"),
      entry("Death Knight's Sword", "swords/textures/item/death_name_sword.png", "swords/previews/death_knight_sword.png"),
      entry("Demigod's Unholy Halberd", "swords/textures/item/demigods_unholy_halberd.png", "swords/previews/demigodsunholyhalberd.png"),
      entry("Demigod's Unholy Blade", "swords/textures/item/demigods_unholy_blade.png", "swords/previews/demigodsunholyblade.png"),
      entry("Demonic Blade", "swords/textures/item/demonicblade.png", "swords/previews/demonicblade.png"),
      entry("Demonic Cleaver", "swords/textures/item/demoniccleaver.png", "swords/previews/demoniccleaver.png"),
      entry("Demon Lord's Great Axe", "swords/textures/item/demonlordgreataxe.png", "swords/previews/demonlordsgreataxe.png"),
      entry("Demon Lord's Sword", "swords/textures/item/demonlordsword.png", "swords/previews/demonlordsword.png"),
      entry("Divine Justice", "swords/textures/item/divine_justice.png", "swords/previews/divine_justice.png"),
      entry("Divine Reaper", "swords/textures/item/divine_reaper.png", "swords/previews/divine_reaper.png"),
      entry("Divine Punisher", "swords/textures/item/divine_punisher.png", "swords/previews/divinepunisher.png"),
      entry("Divine Axe Rhitta", "swords/textures/item/divine_axe_rhitta.png", "swords/previews/divineaxerhitta.png"),
      entry("Dragon Slaying blade", "swords/textures/item/dragon_slaying_blade.png", "swords/previews/dragonslayingblade.png"),
      entry("Edge Of The Astral Plane", "swords/textures/item/edgeoftheastralplane.png", "swords/previews/edgeoftheastralplane.png"),
      entry("Epic Sword", "swords/textures/item/epicsword.png", "swords/previews/epicsword.png"),
      entry("Estoc", "swords/textures/item/estoc.png", "swords/previews/estoc.png"),
      entry("Fallen God's Spear", "swords/textures/item/fallen_god_spear.png", "swords/previews/fallengodspear.png"),
      entry("Fallen God's Sword", "swords/textures/item/fallengodsword.png", "swords/previews/fallengodsword.png"),
      entry("Floral Longsword", "swords/textures/item/floral_longsword.png", "swords/previews/floral_longsword.png"),
      entry("Floral Sabre", "swords/textures/item/floral_sabre.png", "swords/previews/floral_sabre.png"),
      entry("Forest Guardian's Glaive", "swords/textures/item/forest_guardian_glaive.png", "swords/previews/forest_guardian_glaive.png"),
      entry("Frost Axe", "swords/textures/item/frostscytheaxe.png", "swords/previews/frostaxe.png"),
      entry("Frost Blade", "swords/textures/item/frostsblade.png", "swords/previews/frostblade.png"),
      entry("Frost Scythe", "swords/textures/item/frostscythe.png", "swords/previews/frostscythe.png"),
      entry("Wraith Scythe", "swords/textures/item/wraihtscythe.png", "swords/previews/greenscythe.png"),
      entry("Hero Sword", "swords/textures/item/herosword.png", "swords/previews/herosword.png"),
      entry("Holy Moonlight Sword", "swords/textures/item/moonlight.png", "swords/previews/holymoonlightsword.png"),
      entry("Hornet's Needle", "swords/textures/item/hornets_needle.png", "swords/previews/hornetsneedle.png"),
      entry("Jade Halberd", "swords/textures/item/jadehalberd.png", "swords/previews/jadehalberd.png"),
      entry("Katana", "swords/textures/item/katana.png", "swords/previews/katana.png"),
      entry("Legendary Sword", "swords/textures/item/legendarysword.png", "swords/previews/legendarysword.png"),
      entry("Longsword", "swords/textures/item/longsword.png", "swords/previews/longsword.png"),
      entry("Masamune", "swords/textures/item/masamune.png", "swords/previews/masamune.png"),
      entry("Mjolnir", "swords/textures/item/mjolnir.png", "swords/previews/mjolnir.png"),
      entry("Molten Blade", "swords/textures/item/moltenblade.png", "swords/previews/moltenblade.png"),
      entry("Molten Sword", "swords/textures/item/moltensword.png", "swords/previews/moltensword.png"),
      entry("Muramasa", "swords/textures/item/muramasa.png", "swords/previews/muramasa.png"),
      entry("Mystical Spellblade", "swords/textures/item/mystical_spellblade.png", "swords/previews/mysticalspellblade.png"),
      entry("Mythic Blade", "swords/textures/item/mythic_blade.png", "swords/previews/mythicblade.png"),
      entry("Partisan", "swords/textures/item/partisan.png", "swords/previews/partisan.png"),
      entry("Pharaoh's Treasure", "swords/textures/item/bladeofanubis.png", "swords/previews/pharaohs_treasure.png"),
      entry("Power Fuse Hammer", "swords/textures/item/powerfusehammer.png", "swords/previews/powerfusehammer.png"),
      entry("Power Fuse Sword", "swords/textures/item/powerfusesword.png", "swords/previews/powerfusesword.png"),
      entry("Rivers Of Blood", "swords/textures/item/riversofblood.png", "swords/previews/riversofblood.png"),
      entry("Royal Chakram", "swords/textures/item/royal_chakram.png", "swords/previews/royalchakram.png"),
      entry("Royal Rapier", "swords/textures/item/royal_rapier.png", "swords/previews/royalrapier.png"),
      entry("Sabre", "swords/textures/item/sabre.png", "swords/previews/sabre.png"),
      entry("Sculk Cleaver", "swords/textures/item/sculk_cleaver.png", "swords/previews/sculkcleaver.png"),
      entry("Scissor Blade", "swords/textures/item/scissor_blade.png", "swords/previews/scissorblade.png"),
      entry("Sculk Scythe", "swords/textures/item/sculk_scythe.png", "swords/previews/sculkscythe.png"),
      entry("Sculk Sword", "swords/textures/item/sculk_sword.png", "swords/previews/sculksword.png"),
      entry("Silverine Blade", "swords/textures/item/silverine_blade.png", "swords/previews/silverine_blade.png"),
      entry("Sentinel's Will", "swords/textures/item/sentinels_will.png", "swords/previews/sentinels_will.png"),
      entry("Soul Devourer", "swords/textures/item/soul_collector.png", "swords/previews/soul_devourer.png"),
      entry("Soul Collector", "swords/textures/item/soul_devourer.png", "swords/previews/soul_collector.png"),
      entry("Soul Edge", "swords/textures/item/souledgev2.png", "swords/previews/souledge.png"),
      entry("Soul Claws", "swords/textures/item/soul_claws.png", "swords/previews/soulclaws.png"),
      entry("Steel Sword", "swords/textures/item/steelsword.png", "swords/previews/steelsword.png"),
      entry("Soul Harvester", "swords/textures/item/soul_harvester.png", "swords/previews/soulharvester.png"),
      entry("Tengen's Blade", "swords/textures/item/tengen_blade.png", "swords/previews/tengensblade.png"),
      entry("Stop Sign", "swords/textures/item/stop_sign.png", "swords/previews/stop_sign.png"),
      entry("Sunbreak", "swords/textures/item/sunbreak.png", "swords/previews/sunbreak.png"),
      entry("Thunder Bringer", "swords/textures/item/thunderbringer.png", "swords/previews/thunderbringer.png"),
      entry("Terra Blade", "swords/textures/item/terrablad.png", "swords/previews/terrablade.png"),
      entry("Thousand Demon Daggers", "swords/textures/item/thousanddemondaggers.png", "swords/previews/thousanddemondaggers.png"),
      entry("Yoru", "swords/textures/item/yoru.png", "swords/previews/yoru.png"),
      entry("Plague Longsword", "swords/textures/item/toxic_blade.png", "swords/previews/toxic_longsword.png"),
      entry("Vampiric Needle", "swords/textures/item/vampiric_needle.png", "swords/previews/vampiricneedle.png"),
      entry("Wakizashi", "swords/textures/item/wakizashi.png", "swords/previews/wakizashi.png"),
      entry("Whisperwind", "swords/textures/item/whisperwind.png", "swords/previews/whisperwind.png"),
      entry("Wickpiercer", "swords/textures/item/wickpiercer.png", "swords/previews/wickpiercer.png"),
      entry("Thunderbrand", "swords/textures/item/thunderbrand.png", "swords/previews/thunderbrand.png"),
      entry("Watcher Claymore", "swords/textures/item/watcher_claymore.png", "swords/previews/watcher_claymore.png"),
      entry("Watching Warglaive", "swords/textures/item/watching_warglaive.png", "swords/previews/watching_warglaive.png"),
      entry("Waxweaver", "swords/textures/item/waxweaver.png", "swords/previews/waxweaver.png"),
      entry("Star's Edge", "swords/textures/item/stars_edge.png", "swords/previews/stars_edge.png"),
      entry("Storm Bringer", "swords/textures/item/stormbringer.png", "swords/previews/stormbringer.png"),
      entry("Storm's Edge", "swords/textures/item/storms_edge.png", "swords/previews/storms_edge.png"),
      entry("Ribbon Cleaver", "swords/textures/item/ribboncleaver.png", "swords/previews/ribboncleaver.png"),
      entry("Righteous Relic", "swords/textures/item/unique_longsword_holy.png", "swords/previews/righteous_relic.png"),
      entry("Soulrender", "swords/textures/item/soulrender.png", "swords/previews/soulrender.png"),
      entry("Soul Stealer", "swords/textures/item/soulstealer.png", "swords/previews/soulstealer.png"),
      entry("Enigma", "swords/textures/item/enigma.png", "swords/previews/enigma.png"),
      entry("Hearthflame", "swords/textures/item/hearthflame.png", "swords/previews/hearthflame.png"),
      entry("Icewhisper", "swords/textures/item/icewhisper.png", "swords/previews/icewhisper.png"),
      entry("Magi Scythe", "swords/textures/item/magiscythe.png", "swords/previews/magiscythe.png"),
      entry("Arcanethyst", "swords/textures/item/arcanethyst.png", "swords/previews/arcanethyst.png"),
      entry("Awakened Lichblade", "swords/textures/item/lichblade.png", "swords/previews/awakened_lichblade.png"),
      entry("Bramblethorn", "swords/textures/item/bramblethorn.png", "swords/previews/bramblethorn.png"),
      entry("Brimstone Claymore", "swords/textures/item/brimstone_claymore.png", "swords/previews/brimstone_claymore.png"),
      entry("Emberblade", "swords/textures/item/emberblade.png", "swords/previews/emberblade.png"),
      entry("True Excalibur", "swords/textures/item/excalibur_ani.png", "swords/previews/excalibur.png"),
      entry("Requiem of the Ninth Abyss", "swords/textures/item/requiem_of_the_ninth_abyss.png", "swords/previews/requiem_of_hell.png")
   );

   private static SwordsData.SwordEntry entry(String name, String texturePath, String previewPath) {
      return new SwordsData.SwordEntry(name, texturePath, previewPath);
   }

   public static final class SwordEntry {
      private final String name;
      private final String texturePath;
      private final String previewPath;
      private ItemStack cachedStack;

      public SwordEntry(String name, String texturePath, String previewPath) {
         this.name = name;
         this.texturePath = texturePath;
         this.previewPath = previewPath;
      }

      public String name() {
         return this.name;
      }

      public String texturePath() {
         return this.texturePath;
      }

      public String previewPath() {
         return this.previewPath;
      }

      public ItemStack itemStack() {
         if (this.cachedStack == null) {
            try {
               ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
               stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(this.name), List.of()));
               this.cachedStack = stack;
            } catch (Throwable ignored) {
               return ItemStack.EMPTY;
            }
         }

         return this.cachedStack;
      }
   }
}
