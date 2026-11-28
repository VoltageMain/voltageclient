package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.Voltage;
import dev.voltage.api.commands.Command;
import dev.voltage.modules.impl.combat.aura.neuro.NeuroAlgorithm;
import dev.voltage.modules.impl.combat.aura.neuro.NeuroData;
import dev.voltage.modules.impl.combat.aura.neuro.NeuroRecorder;
import dev.voltage.utils.chat.ChatUtils;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.commands.SharedSuggestionProvider;

public final class NeuroCommand extends Command {
   private static final AtomicBoolean TRAINING = new AtomicBoolean(false);

   public NeuroCommand() {
      super("neuro");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(
            this.literal("record")
               .then(this.arg("name", StringArgumentType.word()).executes(ctx -> this.doRecord(StringArgumentType.getString(ctx, "name"))))
               .executes(ctx -> this.doRecord(null))
         )
         .then(this.literal("stop").executes(ctx -> this.doStop()))
         .then(
            this.literal("train")
               .then(this.arg("name", StringArgumentType.word()).executes(ctx -> this.doTrain(StringArgumentType.getString(ctx, "name"))))
               .executes(ctx -> this.doTrain(null))
         )
         .then(
            this.literal("use")
               .then(this.arg("name", StringArgumentType.word()).executes(ctx -> this.doUse(StringArgumentType.getString(ctx, "name"))))
               .executes(ctx -> this.doUse(null))
         )
         .then(this.literal("status").executes(ctx -> this.doStatus()))
         .executes(ctx -> {
            ChatUtils.sendMessage("§b.neuro §7record [имя] §8| §7stop §8| §7train [имя] §8| §7use [имя] §8| §7status");
            return 1;
         });
   }

   private int doRecord(String name) {
      if (NeuroRecorder.INSTANCE.isRecording()) {
         ChatUtils.sendMessage("§eЗапись уже идёт §7[§f" + NeuroData.activeName() + "§7]. Сначала §f.neuro stop§7.");
         return 1;
      }

      if (name != null) {
         NeuroData.setActiveName(name);
         NeuroAlgorithm.INSTANCE.invalidate();
      }

      if (NeuroRecorder.INSTANCE.start()) {
         ChatUtils.sendMessage(
            "§aЗапись ротаций пошла §7[§f"
               + NeuroData.activeName()
               + "§7]. Сэмплов в файле: §f"
               + NeuroRecorder.INSTANCE.totalSamples()
               + "§7. Дерись как обычно, потом §f.neuro stop§7 → §f.neuro train§7."
         );
      } else {
         ChatUtils.sendMessage("§cНе удалось открыть файл сэмплов.");
      }

      return 1;
   }

   private int doStop() {
      if (!NeuroRecorder.INSTANCE.isRecording()) {
         ChatUtils.sendMessage("§eЗапись и так не шла.");
         return 1;
      }

      long session = NeuroRecorder.INSTANCE.stop();
      ChatUtils.sendMessage(
         "§aЗапись остановлена §7[§f"
            + NeuroData.activeName()
            + "§7]. За сессию: §f"
            + session
            + "§7, всего: §f"
            + NeuroRecorder.INSTANCE.totalSamples()
            + "§7. Теперь §f.neuro train§7."
      );
      return 1;
   }

   private int doTrain(String name) {
      if (NeuroRecorder.INSTANCE.isRecording()) {
         ChatUtils.sendMessage("§eСначала §f.neuro stop§e — идёт запись.");
         return 1;
      }

      if (name != null) {
         NeuroData.setActiveName(name);
      }

      if (!TRAINING.compareAndSet(false, true)) {
         ChatUtils.sendMessage("§eОбучение уже идёт, подожди.");
         return 1;
      }

      File samples = NeuroData.samplesFile();
      if (!samples.isFile() || samples.length() == 0L) {
         ChatUtils.sendMessage("§cНет сэмплов. Сначала §f.neuro record§c → подерись → §f.neuro stop§c.");
         TRAINING.set(false);
         return 1;
      }

      String profile = NeuroData.activeName();
      Thread thread = new Thread(() -> this.runTraining(profile), "neuro-train");
      thread.setDaemon(true);
      thread.start();
      ChatUtils.sendMessage("§7Обучение алгоритма запущено §7[§f" + profile + "§7]. Это может занять до минуты…");
      return 1;
   }

   private void runTraining(String profile) {
      try {
         File samples = NeuroData.samplesFile(profile);
         File model = NeuroData.modelFile(profile);
         NeuroAlgorithm.TrainResult result = NeuroAlgorithm.INSTANCE.train(samples, model);
         ChatUtils.sendMessage(
            "§aАлгоритм обучен §7[§f"
               + profile
               + "§7]. Сэмплов: §f"
               + result.samples()
               + "§7, кластеров: §f"
               + result.clusters()
               + "§7, MAE yaw/pitch: §f"
               + format(result.yawMae())
               + "§7/§f"
               + format(result.pitchMae())
               + "§7, время: §f"
               + result.millis()
               + " мс§7."
         );
         ChatUtils.sendMessage("§7Модель сохранена: §f" + model.getAbsolutePath());
      } catch (Throwable t) {
         Voltage.LOGGER.error("Neuro: сбой обучения", t);
         ChatUtils.sendMessage("§cСбой обучения: " + t.getMessage());
      } finally {
         TRAINING.set(false);
      }
   }

   private int doUse(String name) {
      String active = NeuroData.setActiveName(name == null ? NeuroData.activeName() : name);
      NeuroAlgorithm.INSTANCE.invalidate();
      boolean ready = NeuroAlgorithm.INSTANCE.isReady();
      ChatUtils.sendMessage(
         "§bАктивный профиль: §f"
            + active
            + "§7 — алгоритм: "
            + (ready ? "§aзагружен" : "§cмодель не найдена")
            + "§7, файл: §f"
            + NeuroData.modelFile(active).getAbsolutePath()
      );
      return 1;
   }

   private int doStatus() {
      File samples = NeuroData.samplesFile();
      File model = NeuroData.modelFile();
      ChatUtils.sendMessage(
         "§bNeuro §7[§f"
            + NeuroData.activeName()
            + "§7] — запись: §f"
            + (NeuroRecorder.INSTANCE.isRecording() ? "§aидёт" : "§cнет")
            + "§7, сэмплов: §f"
            + NeuroRecorder.INSTANCE.totalSamples()
            + "§7, модель: §f"
            + (model.isFile() ? (NeuroAlgorithm.INSTANCE.isReady() ? "§aготова" : "§eесть файл") : "§cнет")
            + "§7, обучение: §f"
            + (TRAINING.get() ? "§eидёт" : "нет")
      );
      ChatUtils.sendMessage(
         "§7samples: §f"
            + samples.getAbsolutePath()
            + "§7 | model: §f"
            + model.getAbsolutePath()
      );
      return 1;
   }

   private static String format(double value) {
      return String.format(Locale.ROOT, "%.3f", value);
   }
}
