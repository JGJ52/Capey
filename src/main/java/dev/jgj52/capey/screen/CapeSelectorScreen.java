package dev.jgj52.capey.screen;

import dev.jgj52.capey.Capey;
import dev.jgj52.capey.util.Cape;
import dev.jgj52.capey.util.Drawer;
import dev.jgj52.capey.util.Player;
import dev.jgj52.screenapi.screen.BetterScreen;
import dev.jgj52.screenapi.widget.PlayerWithCapeWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static dev.jgj52.screenapi.version.VScreen.setScreen;
import static dev.jgj52.screenapi.version.VWidget.setVisible;

public abstract class CapeSelectorScreen extends BetterScreen {
    private static final Minecraft mc = Minecraft.getInstance();

    public static onClickI selectCape = (Player player, Cape cape, boolean background, Button edit, Button delete, Button steal, MouseButtonEvent event, boolean doubleClick) -> {
        String nowUUID = player.getUUID().toString();
        String capeUUID = cape.getUUID().toString();
        if (background) {
            Capey.local.get().addProperty(nowUUID, "");
            Player.setCape("");
        } else {
            Capey.local.get().addProperty(nowUUID, capeUUID);
            Player.setCape(capeUUID);
        }
        Capey.local.save();
        player.reFetch();

        boolean isOwn = player.getUUID().equals(cape.getUploader()) && !background;
        if (edit != null) setVisible(edit, isOwn);
        if (delete != null) setVisible(delete, isOwn);
        if (steal != null) setVisible(steal, !isOwn);
    };

    @FunctionalInterface
    public interface onClickI {
        void accept(Player player, Cape cape, boolean background, Button edit, Button delete, Button steal, MouseButtonEvent event, boolean doubleClick);
    }

    private final Player local;
    private final List<Cape> capes;
    private final onClickI onClickE;
    public CapeSelectorScreen(Player local, List<Cape> capes, onClickI onClick) {
        this.local = local;
        this.capes = capes;
        this.onClickE = onClick;
    }

    private Button edit;
    private Button delete;
    private Button steal;

    @Override
    protected int getScrollSpeed() {
        return 30;
    }

    protected abstract void reOpen();

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics) { int mouseX = graphics.mouseX(); int mouseY = graphics.mouseY(); float a = graphics.partialTicks();
        super.render(graphics);

        Drawer.level(graphics, font, width);
    }

    @Override
    protected void createWidgets(Font font) {
        AtomicInteger offset = new AtomicInteger();
        int perRow = mc.getWindow().getGuiScaledWidth() / 80 - 2;
        Supplier<Cape> selected = local::getCape;
        List<PlayerWithCapeWidget> all = new ArrayList<>();

        capes.forEach(cape -> {
            while (!cape.isLoaded()) {}
            Player player = Player.of(cape.getUploader());
            Supplier<PlayerSkin> skinWithCape = cape.fromSkin(player.getSkin());

            int i = offset.getAndIncrement();
            all.add(widget(new PlayerWithCapeWidget(
                    (i % perRow) * 80 + (width - perRow * 80) / 2,
                    (i / perRow) * 100 + 50,
                    70,
                    100,
                    skinWithCape
            ) {
                @Override
                protected void renderPlayer(@NotNull GuiGraphicsExtractor graphics) { int mouseX = graphics.mouseX(); int mouseY = graphics.mouseY(); float a = graphics.partialTicks();
                    super.renderPlayer(graphics);

                    if (selected.get() == cape && !background()) {
                        all.forEach(w -> w.background(false));
                        background(true);
                    } else if (selected.get() == null && background()) {
                        background(false);
                    }
                }

                @Override
                public void onClick(@NotNull MouseButtonEvent event, boolean doubleClick) {
                    onClickE.accept(local, cape, background(), edit, delete, steal, event, doubleClick);
                }
            }));
            Component name = Component.literal(cape.getName());
            int add = font.width(name) > 70 ? 2 : 35 - font.width(name) / 2;
            widget(new StringWidget(
                    (i % perRow) * 80 + (width - perRow * 80) / 2 + add,
                    (i / perRow) * 100 + 90 + 50,
                    70,
                    font.lineHeight,
                    name,
                    font
            ));
        });
        widget(
                Button.builder(
                                Component.translatable("capey.config.main.elytra"),
                                button -> PlayerWithCapeWidget.FakePlayer.elytra()
                        )
                        .bounds(10, 10, 80, 20)
                        .build(),
                "elytra",
                true
        );

        boolean isOwn;
        try {
            isOwn = local.getUUID().equals(selected.get().getUploader());
        } catch (NullPointerException ignored) {
            isOwn = false;
        }

        edit = widget(
                Button.builder(
                                Component.translatable("capey.config.my.edit"),
                                button -> {
                                    Cape current = selected.get();
                                    if (current == null) return;

                                    UUID nowUUID = Player.getCurrentUUID();
                                    if (!nowUUID.equals(current.getUploader())) return;

                                    setScreen(new EditCapeScreen(this, current));
                                }
                        )
                        .bounds(width - 130, height - 30, 120, 20)
                        .build()
        );
        setVisible(edit, isOwn);

        delete = widget(
                Button.builder(
                                Component.translatable("capey.config.my.delete"),
                                button -> {
                                    Cape current = selected.get();
                                    if (current == null) return;

                                    UUID nowUUID = Player.getCurrentUUID();
                                    if (!nowUUID.equals(current.getUploader())) return;

                                    Cape.deleteCape(current.getUUID()).thenAccept(success -> {
                                        if (success) {
                                            Cape.all(true);
                                            mc.execute(() -> {
                                                onClose();
                                                Capey.local.get().remove(local.getUUID().toString());
                                                local.reFetch();
                                                current.unload();
                                            });
                                        }
                                    });
                                }
                        )
                        .bounds(10, height - 30, 120, 20)
                        .build()
        );
        setVisible(delete, isOwn);

        steal = widget(
                Button.builder(
                                Component.translatable("capey.config.steal"),
                                button -> {
                                    Cape current = selected.get();
                                    if (current == null) return;

                                    UUID nowUUID = Player.getCurrentUUID();
                                    if (nowUUID.equals(current.getUploader())) return;

                                    Cape.stealCape(current.getUUID()).thenAccept(success -> {
                                        if (success) {
                                            Cape.all(true);
                                            mc.execute(this::reOpen);
                                        }
                                    });
                                }
                        )
                        .bounds(10, height - 30, 120, 20)
                        .build()
        );
        setVisible(steal, !isOwn);
    }
}
