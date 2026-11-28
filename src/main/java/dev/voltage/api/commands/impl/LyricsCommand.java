package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.modules.impl.render.lyrics.Lyrics3D;
import dev.voltage.utils.chat.ChatUtils;
import net.minecraft.commands.SharedSuggestionProvider;

public final class LyricsCommand extends Command {
   public LyricsCommand() {
      super("lyrics");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)builder.then(
                              this.literal("play").executes(context -> {
                                 if (this.instance() == null) {
                                    return 1;
                                 }

                                 this.instance().play();
                                 ChatUtils.sendMessage(this.instance().isPlaying() ? "Лирика: воспроизведение запущено." : "Лирика: текст не загружен.");
                                 return 1;
                              })
                           ))
                           .then(this.literal("pause").executes(context -> {
                              if (this.instance() == null) {
                                 return 1;
                              }

                              this.instance().pause();
                              ChatUtils.sendMessage("Лирика: пауза.");
                              return 1;
                           })))
                        .then(this.literal("toggle").executes(context -> {
                           if (this.instance() == null) {
                              return 1;
                           }

                           this.instance().togglePlayPause();
                           ChatUtils.sendMessage(this.instance().statusInfo());
                           return 1;
                        })))
                     .then(this.literal("stop").executes(context -> {
                        if (this.instance() == null) {
                           return 1;
                        }

                        this.instance().stop();
                        ChatUtils.sendMessage("Лирика: остановлено и сброшено.");
                        return 1;
                     })))
                  .then(this.literal("track").then(((RequiredArgumentBuilder)this.arg("название", StringArgumentType.greedyString()).executes(context -> {
                     if (this.instance() == null) {
                        return 1;
                     }

                     String title = (String)context.getArgument("название", String.class);
                     this.instance().loadTrack(title, "");
                     ChatUtils.sendMessage("Лирика: ищу текст — " + title);
                     return 1;
                  })).then(this.arg("исполнитель", StringArgumentType.greedyString()).executes(context -> {
                     if (this.instance() == null) {
                        return 1;
                     }

                     String title = (String)context.getArgument("название", String.class);
                     String artist = (String)context.getArgument("исполнитель", String.class);
                     this.instance().loadTrack(title, artist);
                     ChatUtils.sendMessage("Лирика: ищу текст — " + title + " (" + artist + ")");
                     return 1;
                  })))))
               .then(this.literal("seek").then(this.arg("время", StringArgumentType.word()).executes(context -> {
                  if (this.instance() == null) {
                     return 1;
                  } else {
                     long ms = parseTime((String)context.getArgument("время", String.class));
                     if (ms < 0L) {
                        ChatUtils.sendMessage("Лирика: формат времени mm:ss или mm:ss.xx");
                        return 1;
                     } else {
                        this.instance().seek(ms);
                        ChatUtils.sendMessage("Лирика: перемотано на " + this.instance().statusInfo());
                        return 1;
                     }
                  }
               }))))
            .then(
               this.literal("test")
                  .executes(
                     context -> {
                        if (this.instance() == null) {
                           return 1;
                        }

                        this.instance().spawnTestLine();
                        ChatUtils.sendMessage(
                           "§a[Lyrics3D]§f Тестовая строка спавнится перед камерой на 5 сек. Если её не видно — проблема в рендере, если видна — в детекте музыки."
                        );
                        return 1;
                     }
                  )
            ))
         .then(this.literal("info").executes(context -> {
            if (this.instance() == null) {
               return 1;
            }

            ChatUtils.sendMessage(this.instance().statusInfo());
            return 1;
         }));
   }

   private Lyrics3D instance() {
      Lyrics3D module = Lyrics3D.INSTANCE;
      if (module == null) {
         ChatUtils.sendMessage("Лирика: модуль недоступен.");
         return null;
      }

      if (!module.isEnabled()) {
         module.toggle();
      }

      return module;
   }

   private static long parseTime(String input) {
      try {
         String[] parts = input.split(":");
         if (parts.length != 2) {
            return -1L;
         }

         long minutes = Long.parseLong(parts[0].trim());
         String secondsStr = parts[1].trim();
         long seconds = 0L;
         long millis = 0L;
         if (secondsStr.contains(".")) {
            String[] secParts = secondsStr.split("\\.");
            seconds = Long.parseLong(secParts[0]);
            String frac = secParts[1];
            millis = Long.parseLong(frac) * (frac.length() == 1 ? 100 : (frac.length() == 2 ? 10 : 1));
         } else {
            seconds = Long.parseLong(secondsStr);
         }

         return minutes * 60000L + seconds * 1000L + millis;
      } catch (Exception e) {
         return -1L;
      }
   }
}
