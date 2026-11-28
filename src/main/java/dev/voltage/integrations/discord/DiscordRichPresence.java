package dev.voltage.integrations.discord;

import dev.voltage.Voltage;
import dev.voltage.integrations.session.SessionInfo;
import dev.voltage.utils.client.ServerUtil;
import java.io.IOException;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ByteChannel;
import java.nio.channels.FileChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class DiscordRichPresence {
   public static final String APPLICATION_ID = "1532450850763575436";
   private final String applicationId;
   private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
      Thread thread = new Thread(runnable, "Voltage-Discord-RPC");
      thread.setDaemon(true);
      return thread;
   });
   private volatile ByteChannel pipe;
   private final long startTime = System.currentTimeMillis();
   private volatile String lastActivity = "";
   private volatile long nextConnectAttempt;

   public DiscordRichPresence() {
      this.applicationId = APPLICATION_ID;
   }

   public void start() {
      this.executor.scheduleWithFixedDelay(this::refresh, 0L, 10L, TimeUnit.SECONDS);
   }

   public void stop() {
      this.executor.shutdownNow();
      this.closePipe();
   }

   private void refresh() {
      try {
         String server = currentServer();
         String payload = this.activityPayload(server);
         if (!payload.equals(this.lastActivity) || this.pipe == null || !this.pipe.isOpen()) {
            this.ensureConnected();
            if (this.pipe != null && this.pipe.isOpen()) {
               this.send(1, payload);
               this.lastActivity = payload;
            }
         }
      } catch (Exception exception) {
         this.lastActivity = "";
         this.closePipe();
         Voltage.LOGGER.warn("Discord RPC update failed: {}", exception.getMessage());
      }
   }

   private void ensureConnected() throws IOException {
      if (this.pipe == null || !this.pipe.isOpen()) {
         if (System.currentTimeMillis() >= this.nextConnectAttempt) {
            this.nextConnectAttempt = System.currentTimeMillis() + 15000L;
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) {
               for (int index = 0; index < 10; index++) {
                  try {
                     FileChannel candidate = FileChannel.open(Path.of("\\\\.\\pipe\\discord-ipc-" + index), StandardOpenOption.READ, StandardOpenOption.WRITE);
                     this.pipe = candidate;
                     this.handshake(index);
                     return;
                  } catch (IOException var5) {
                  }
               }
            } else {
               String xdg = System.getenv("XDG_RUNTIME_DIR");
               for (int index = 0; index < 10; index++) {
                  String[] candidates = xdg != null && !xdg.isBlank() ? new String[]{xdg + "/discord-ipc-" + index, "/tmp/discord-ipc-" + index} : new String[]{"/tmp/discord-ipc-" + index};
                  for (String candidatePath : candidates) {
                     try {
                        SocketChannel candidate = SocketChannel.open();
                        candidate.connect(UnixDomainSocketAddress.of(candidatePath));
                        this.pipe = candidate;
                        this.handshake(index);
                        return;
                     } catch (IOException var6) {
                     }
                  }
               }
            }
         }
      }
   }

   private void handshake(int index) throws IOException {
      this.send(0, "{\"v\":1,\"client_id\":\"" + json(this.applicationId) + "\"}");
      this.awaitReady();
      Voltage.LOGGER.info("Connected to Discord RPC pipe {}", index);
   }

   private void awaitReady() throws IOException {
      ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
      this.readFully(header);
      header.flip();
      int opcode = header.getInt();
      int size = header.getInt();
      if (opcode == 1 && size >= 0 && size <= 1048576) {
         this.readFully(ByteBuffer.allocate(size));
      } else {
         throw new IOException("Unexpected Discord handshake response");
      }
   }

   private void readFully(ByteBuffer buffer) throws IOException {
      while (buffer.hasRemaining()) {
         if (this.pipe.read(buffer) < 0) {
            throw new IOException("Discord IPC pipe closed");
         }
      }
   }

   private String activityPayload(String server) {
      SessionInfo.refresh();
      String nickname = SessionInfo.displayUsername();
      long uid = SessionInfo.uid();
      String identity = uid >= 0L ? nickname + " | UID: " + uid : nickname;
      return "{\"cmd\":\"SET_ACTIVITY\",\"nonce\":\"voltage\",\"args\":{\"pid\":"
         + ProcessHandle.current().pid()
         + ",\"activity\":{\"details\":\""
         + json(server)
         + "\",\"state\":\""
         + json(identity)
         + "\",\"timestamps\":{\"start\":"
         + this.startTime
         + "}}}}";
   }

   private static String currentServer() {
      Minecraft minecraft = Minecraft.getInstance();
      ServerData data = minecraft.getCurrentServer();
      if (data == null) {
         return minecraft.getSingleplayerServer() != null ? "Singleplayer" : "Main Menu";
      }

      String label = data.ip != null && !data.ip.isBlank() ? data.ip : ServerUtil.getServer();
      int anarchy = ServerUtil.getAnarchy();
      return anarchy > 0 ? label + " • Anarchy-" + anarchy : label;
   }

   private void send(int opcode, String json) throws IOException {
      byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
      ByteBuffer buffer = ByteBuffer.allocate(8 + bytes.length).order(ByteOrder.LITTLE_ENDIAN);
      buffer.putInt(opcode).putInt(bytes.length).put(bytes).flip();

      while (buffer.hasRemaining()) {
         this.pipe.write(buffer);
      }
   }

   private void closePipe() {
      ByteChannel current = this.pipe;
      this.pipe = null;
      if (current != null) {
         try {
            current.close();
         } catch (IOException var3) {
         }
      }
   }

   private static String json(String value) {
      return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
   }
}
