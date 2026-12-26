package ru.orelalerts;

import com.mojang.logging.LogUtils;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.*;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.*;

final class Monitor {
    static volatile Signals current = Signals.UNKNOWN;
    static volatile boolean online;
    private static ScheduledExecutorService worker;
    private static final String REGION = "https://bplarussia.ru/region/orlovskaya-oblast/";

    static void start(ServerStartedEvent event) {
        var file = event.getServer().getWorldPath(LevelResource.ROOT).resolve("orelalerts.dat");
        current = Signals.UNKNOWN;
        online = false;
        if (Files.exists(file)) {
            try {
                byte[] data = Files.readAllBytes(file);
                if(data.length == 2 && Math.abs(data[0]) <= 1 && Math.abs(data[1]) <= 1)
                    current = new Signals(data[0], data[1]);
            } catch(Exception e) { LogUtils.getLogger().warn("Cannot read Orel Alerts cache",e); }
        }
        worker = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("Orel Alerts").factory());
        var owner = worker;
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
        worker.scheduleWithFixedDelay(new Runnable() {
          int rounds;
          public void run() {
            try {
                Signals next = read(client, REGION);
                boolean backfill = rounds++ % 20 == 0;
                if(backfill) {
                    for(int page=2; page<=4 && next.incomplete(); page++) {
                        try { next = next.fill(read(client, REGION+"page/"+page+"/")); }
                        catch(Exception unavailable) { break; }
                    }
                }
                synchronized(Monitor.class) {
                    if(worker != owner) return;
                    next = next.fill(current);
                    online = true;
                    if(!next.equals(current)) {
                        current = next;
                        Files.write(file, new byte[]{(byte)next.drone(),(byte)next.missile()});
                    }
                }
            } catch(Exception error) {
                synchronized(Monitor.class) {
                    if(worker != owner) return;
                    online = false;
                    LogUtils.getLogger().warn("Orel Alerts update failed: {}", error.toString());
                }
            }
          }
        },0,30,TimeUnit.SECONDS);
    }

    static Signals read(HttpClient client, String url) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12))
            .header("User-Agent","OrelAlerts/1.0 Minecraft").GET().build();
        var result = client.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if(result.statusCode()!=200) throw new java.io.IOException("HTTP "+result.statusCode());
        return Signals.parse(result.body());
    }

    static synchronized void stop(ServerStoppingEvent event) {
        if(worker != null) worker.shutdownNow();
        worker = null;
    }
}
