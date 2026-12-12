package agent.neoforge;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * NeoForge 1.21.1 入口：只做事件转发，实际逻辑都在 {@link NeoForgeAdapter}。
 */
@Mod("kajiulibot")
public class KajiuliNeoForge {

    private final NeoForgeAdapter adapter = new NeoForgeAdapter();

    public KajiuliNeoForge() {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        adapter.onServerStarted(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        adapter.onServerStopping();
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        adapter.onTick();
    }

    @SubscribeEvent
    public void onChat(ServerChatEvent event) {
        adapter.onChat(event.getPlayer().getGameProfile().getName(), event.getRawText());
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        adapter.onPlayerJoin(event.getEntity().getGameProfile().getName());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        adapter.onPlayerQuit(event.getEntity().getGameProfile().getName());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        adapter.registerCommands(event.getDispatcher());
    }
}
