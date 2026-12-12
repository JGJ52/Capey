package dev.jgj52.capey.util;

import com.google.common.net.HttpHeaders;
import com.mojang.authlib.GameProfile;
import dev.jgj52.capey.Capey;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Supplier;

public class Player {
    private static final ExecutorService fetcher = Executors.newVirtualThreadPerTaskExecutor();
    private static final HttpClient client = HttpClient.newHttpClient();
    private static final Minecraft mc = Minecraft.getInstance();
    private static final Map<UUID, Player> players = new ConcurrentHashMap<>();
    public static Player of(UUID uuid) {
        if (uuid == null) return null;
        return players.computeIfAbsent(uuid, Player::new);
    }
    public static void reFetchAll() {
        players.values().forEach(Player::reFetch);
    }
    private static final Semaphore semaphore = new Semaphore(5);

    public static UUID getCurrentUUID() {
        return mc.player != null ? mc.player.getUUID() : mc.getUser().getProfileId();
    }
    public static String getToken() {
        String uuid = getCurrentUUID().toString();

        return Capey.tokens.get().has(uuid)
                ? Capey.tokens.get().get(uuid).getAsString()
                : "";
    }

    public static CompletableFuture<Boolean> setCape(String uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/player"))
                        .POST(HttpRequest.BodyPublishers.ofString(uuid))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                getToken()
                        )
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.out.println(response.body());
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return false;
        }, fetcher);
    }

    private final UUID uuid;
    private GameProfile profile;
    private Supplier<PlayerSkin> skin;
    private volatile UUID cape;

    private Player(UUID uuid) {
        this.uuid = uuid;
        profile = new GameProfile(uuid, "");
        skin = mc.getSkinManager().createLookup(profile, true);
        fetcher.submit(() -> {
            Optional<GameProfile> opt = mc.services().profileResolver().fetchById(uuid);
            profile = opt.orElse(profile);
            mc.execute(() ->
                skin = mc.getSkinManager().createLookup(profile, true)
            );
        });
        reFetch();
    }

    public void reFetch(boolean local) {
        if (local && Capey.local.has(uuid.toString())) {
            try {
                cape = UUID.fromString(Capey.local.get(uuid.toString()).getAsString());
            } catch (IllegalArgumentException e) {
                cape = null;
            }
            return;
        }
        fetcher.submit(() -> {
            try {
                semaphore.acquire();

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/player/" + uuid))
                        .GET()
                        .build();

                HttpResponse<String> cape = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (cape.statusCode() == 404) {
                    this.cape = null;
                }
                if (cape.statusCode() == 200) {
                    this.cape = UUID.fromString(cape.body());
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
        });
    }
    public void reFetch() {
        reFetch(true);
    }

    public Supplier<PlayerSkin> getSkin() {
        return () -> skin.get();
    }

    public UUID getUUID() {
        return uuid;
    }

    public Cape getCape() {
        if (cape == null) return null;
        return Cape.of(cape);
    }
}
