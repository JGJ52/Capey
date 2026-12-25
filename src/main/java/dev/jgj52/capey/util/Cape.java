package dev.jgj52.capey.util;

import com.google.common.net.HttpHeaders;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
//? if < 26.4 {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
 *///? } else {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//? }
import net.minecraft.resources.*;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.core.ClientAsset;
import org.jetbrains.annotations.NotNull;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

public class Cape {
    private static final ExecutorService fetcher = Executors.newVirtualThreadPerTaskExecutor();
    private static final HttpClient client = HttpClient.newHttpClient();
    private static final Minecraft mc = Minecraft.getInstance();
    private static final Gson gson = new Gson();
    private static final Map<UUID, Cape> capes = new ConcurrentHashMap<>();
    public static Cape of(UUID uuid) {
        return capes.computeIfAbsent(uuid, Cape::new);
    }
    private static List<JsonObject> all;
    public static List<JsonObject> all(boolean reload) {
        if (!reload) return all;
        List<JsonObject> capes = new ArrayList<>();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(new URI("https://api.capey.app/v1/capes"))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonArray array = gson.fromJson(response.body(), JsonArray.class);
                array.forEach(s -> capes.add(s.getAsJsonObject()));
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        all = capes;
        return capes;
    }
    public static void add(JsonObject cape) {
        all.add(cape);
    }

    //? if >= 26.4 {
    private record GpuHandle(GpuTexture texture, GpuTextureView view) {
        void close() {
            view.close();
            texture.close();
        }
    }
    private static final Map<Identifier, GpuHandle> gpuHandles = new ConcurrentHashMap<>();
    //? }

    private static final Semaphore semaphore = new Semaphore(5);

    public static CompletableFuture<Boolean> createCape(String name, boolean elytra, byte[] png) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                semaphore.acquire();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/cape"))
                        .POST(
                                HttpRequest.BodyPublishers.ofByteArray(png)
                        )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                Player.getToken()
                        )
                        .header(
                                HttpHeaders.CONTENT_TYPE,
                                "image/png"
                        )
                        .header(
                                "X-Cape-Name",
                                name
                        )
                        .header(
                                "X-Cape-Change-Elytra",
                                String.valueOf(elytra)
                        )
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.out.println(response.statusCode());
                    System.out.println(response.body());
                } else {
                    return true;
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
            return false;
        }, fetcher);
    }
    public static CompletableFuture<Boolean> stealCape(UUID cape) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                semaphore.acquire();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/cape/" + cape))
                        .PUT(HttpRequest.BodyPublishers.noBody())
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                Player.getToken()
                        )
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.out.println(response.statusCode());
                    System.out.println(response.body());
                } else {
                    return true;
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
            return false;
        }, fetcher);
    }
    public static CompletableFuture<HttpResponse<byte[]>> fetchCape(UUID cape, Map<String, String> headers) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                semaphore.acquire();
                HttpRequest.Builder builder = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/cape/" + cape))
                        .GET();

                headers.forEach(builder::header);

                return client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
        }, fetcher);
    }
    public static CompletableFuture<HttpResponse<byte[]>> fetchCape(UUID cape) {
        return fetchCape(cape, Map.of());
    }
    public static CompletableFuture<Boolean> editCape(UUID uuid, String name, boolean elytra, byte[] png) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                semaphore.acquire();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/cape/" + uuid))
                        .POST(
                                HttpRequest.BodyPublishers.ofByteArray(png)
                        )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                Player.getToken()
                        )
                        .header(
                                HttpHeaders.CONTENT_TYPE,
                                "image/png"
                        )
                        .header(
                                "X-Cape-Name",
                                name
                        )
                        .header(
                                "X-Cape-Change-Elytra",
                                String.valueOf(elytra)
                        )
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.out.println(response.statusCode());
                    System.out.println(response.body());
                } else {
                    return true;
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
            return false;
        }, fetcher);
    }
    public static CompletableFuture<Boolean> deleteCape(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                semaphore.acquire();
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(new URI("https://api.capey.app/v1/cape/" + uuid))
                        .DELETE()
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                Player.getToken()
                        )
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    System.out.println(response.statusCode());
                    System.out.println(response.body());
                } else {
                    return true;
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                semaphore.release();
            }
            return false;
        }, fetcher);
    }

    public static Identifier loadCape(UUID cape, NativeImage image) {
        Identifier identifier = Identifier.fromNamespaceAndPath("capey", "capes/" + cape);

        //? if < 26.4 {
        /*DynamicTexture texture = new DynamicTexture(() -> "capey:capes/" + cape, image);
        mc.getTextureManager().register(identifier, texture);
        *///? } else {
        GpuHandle old = gpuHandles.remove(identifier);
        if (old != null) old.close();

        GpuDevice device = RenderSystem.getDevice();
        GpuTexture texture = device.createTexture(
                identifier::toString,
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM,
                image.getWidth(),
                image.getHeight(),
                1,
                1
        );
        image.writeToGpuTexture(device.createCommandEncoder(), texture);

        GpuTextureView view = device.createTextureView(texture);
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        TextureResources resources = new TextureResources(texture, view, sampler);
        mc.getTextureManager().registerProvider(identifier, new ExternalTextureProvider(resources));
        gpuHandles.put(identifier, new GpuHandle(texture, view));
        //? }

        return identifier;
    }

    private final UUID uuid;
    private NativeImage image;
    private Identifier identifier;
    private volatile String name;
    private volatile boolean elytra;
    private volatile UUID uploader;
    private volatile boolean isLoaded = false;

    private Cape(UUID uuid) {
        this.uuid = uuid;
        reFetch();
    }

    public String getName() {
        return name;
    }

    public boolean changesElytra() {
        return elytra;
    }

    public UUID getUploader() {
        return uploader;
    }

    public boolean isLoaded() {
        return isLoaded;
    }

    public NativeImage getImage() {
        return image;
    }

    public void reFetch() {
        fetchCape(uuid).thenAccept(response -> {
            if (response.statusCode() == 404) {
                mc.execute(() -> {
                    unload();
                    identifier = null;
                });
            }
            if (response.statusCode() == 200) {
                mc.execute(() -> {
                    try {
                        unload();
                        if (image != null) image.close();
                        image = NativeImage.read(response.body());

                        this.identifier = loadCape(uuid, image);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });
            }
            name = response.headers().firstValue("X-Cape-Name").orElse("");
            elytra = response.headers().firstValue("X-Cape-Change-Elytra").map(Boolean::parseBoolean).orElseThrow();
            uploader = response.headers().firstValue("X-Capey-Uploader").map(UUID::fromString).orElseThrow();
            isLoaded = true;
        });
    }

    public void unload() {
        if (identifier == null) return;
        mc.getTextureManager().release(identifier);
        //? if >= 26.4 {
        GpuHandle handle = gpuHandles.remove(identifier);
        if (handle != null) handle.close();
        //? }
    }

    public Supplier<PlayerSkin> fromSkin(Supplier<PlayerSkin> original) {
        return () -> {
            PlayerSkin orig = original.get();
            if (getIdentifier() == null) return orig;
            return new PlayerSkin(
                    orig.body(),
                    new TextureImpl(getIdentifier()), changesElytra() ? new TextureImpl(getIdentifier()) : orig.elytra() == null ? orig.cape() : orig.elytra(),
                    orig.model(),
                    orig.secure()
            );
        };
    }

    public static Supplier<PlayerSkin> emptySkin(Identifier identifier) {
        return () -> new PlayerSkin(
                new TextureImpl(Identifier.fromNamespaceAndPath("capey", "skins/empty.png")),
                new TextureImpl(identifier), new TextureImpl(identifier),
                PlayerModelType.SLIM,
                false
        );
    }

    public record TextureImpl(Identifier identifier) implements ClientAsset.Texture {
        @Override
        public @NotNull Identifier texturePath() {
            return identifier;
        }

        @Override
        public @NotNull Identifier id() {
            return identifier;
        }
    }

    public UUID getUUID() {
        return uuid;
    }

    public Identifier getIdentifier() {
        return identifier;
    }
}
