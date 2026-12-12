package mimod;

import java.io.IOException;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

@Mod(modid = "mimod", name = "Mi Mod", version = "1.0", clientSideOnly = true)
public class MiMod {
    static final String[] NAMES = {"Efecto kill", "Efecto hit", "Efecto salto", "HUD", "Boost FPS"};
    static final boolean[] on = {true, true, true, true, false};
    static Configuration cfg;
    final Minecraft mc = Minecraft.getMinecraft();
    final KeyBinding menu = new KeyBinding("Menu de Mi Mod", Keyboard.KEY_RSHIFT, "Mi Mod");
    final ArrayDeque<Long> clicks = new ArrayDeque<Long>();
    EntityLivingBase target;
    long hitTime;
    boolean boosted, oldFancy, oldShadows, oldVsync;
    int oldClouds, oldAo, oldDistance, oldLimit;

    @Mod.EventHandler
    public void init(FMLPreInitializationEvent e) {
        cfg = new Configuration(e.getSuggestedConfigurationFile());
        for (int i = 0; i < on.length; i++) on[i] = cfg.get("general", NAMES[i], on[i]).getBoolean();
        cfg.save();
        ClientRegistry.registerKeyBinding(menu);
        MinecraftForge.EVENT_BUS.register(this);
    }

    void burst(EntityLivingBase t, EnumParticleTypes type, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            mc.theWorld.spawnParticle(type, t.posX, t.posY + t.height / 2, t.posZ,
                    Math.cos(a) * speed, (Math.random() - 0.5) * speed, Math.sin(a) * speed);
        }
    }

    @SubscribeEvent
    public void attack(AttackEntityEvent e) {
        if (e.entityPlayer != mc.thePlayer || !(e.target instanceof EntityLivingBase)) return;
        target = (EntityLivingBase) e.target;
        hitTime = System.currentTimeMillis();
        if (on[1]) burst(target, EnumParticleTypes.CRIT, 16, 0.5);
    }

    @SubscribeEvent
    public void jump(LivingJumpEvent e) {
        if (on[2] && e.entity == mc.thePlayer) {
            for (int i = 0; i < 20; i++) {
                double a = Math.PI * 2 * i / 20;
                mc.theWorld.spawnParticle(EnumParticleTypes.CLOUD, e.entity.posX, e.entity.posY, e.entity.posZ,
                        Math.cos(a) * 0.15, 0, Math.sin(a) * 0.15);
            }
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || mc.theWorld == null) return;
        if (menu.isPressed()) mc.displayGuiScreen(new Menu());
        if (target != null) {
            if (System.currentTimeMillis() - hitTime > 3000 || target.worldObj != mc.theWorld) target = null;
            else if (target.getHealth() <= 0) {
                if (on[0]) {
                    burst(target, EnumParticleTypes.FIREWORKS_SPARK, 40, 0.35);
                    burst(target, EnumParticleTypes.SMOKE_LARGE, 20, 0.1);
                    mc.thePlayer.playSound("random.orb", 1F, 0.8F);
                }
                target = null;
            }
        }
        if (on[4] != boosted) boost(on[4]);
    }

    void boost(boolean enable) {
        net.minecraft.client.settings.GameSettings g = mc.gameSettings;
        if (enable) {
            oldFancy = g.fancyGraphics; oldShadows = g.entityShadows; oldVsync = g.enableVsync;
            oldClouds = g.clouds; oldAo = g.ambientOcclusion;
            oldDistance = g.renderDistanceChunks; oldLimit = g.limitFramerate;
            g.fancyGraphics = false; g.entityShadows = false; g.enableVsync = false;
            g.clouds = 0; g.ambientOcclusion = 0;
            g.renderDistanceChunks = Math.min(6, oldDistance); g.limitFramerate = 260;
        } else {
            g.fancyGraphics = oldFancy; g.entityShadows = oldShadows; g.enableVsync = oldVsync;
            g.clouds = oldClouds; g.ambientOcclusion = oldAo;
            g.renderDistanceChunks = oldDistance; g.limitFramerate = oldLimit;
        }
        Display.setVSyncEnabled(g.enableVsync);
        boosted = enable;
        mc.renderGlobal.loadRenderers();
    }

    @SubscribeEvent
    public void mouse(MouseEvent e) {
        if (e.button == 0 && e.buttonstate) clicks.add(System.currentTimeMillis());
    }

    void key(KeyBinding k, String label, int x, int y, int w) {
        boolean down = k.isKeyDown();
        Gui.drawRect(x, y, x + w, y + 18, down ? 0xCCFFFFFF : 0x99000000);
        mc.fontRendererObj.drawString(label, x + (w - mc.fontRendererObj.getStringWidth(label)) / 2, y + 5,
                down ? 0x000000 : 0xFFFFFF);
    }

    @SubscribeEvent
    public void hud(RenderGameOverlayEvent.Text e) {
        while (!clicks.isEmpty() && System.currentTimeMillis() - clicks.peek() > 1000) clicks.poll();
        if (!on[3] || mc.gameSettings.showDebugInfo) return;
        mc.fontRendererObj.drawStringWithShadow("FPS " + Minecraft.getDebugFPS() + "  CPS " + clicks.size(), 4, 4, 0xFFFFFF);
        key(mc.gameSettings.keyBindForward, "W", 24, 16, 18);
        key(mc.gameSettings.keyBindLeft, "A", 4, 36, 18);
        key(mc.gameSettings.keyBindBack, "S", 24, 36, 18);
        key(mc.gameSettings.keyBindRight, "D", 44, 36, 18);
        key(mc.gameSettings.keyBindJump, "---", 4, 56, 58);
        int y = 80;
        for (int i = 3; i >= 0; i--) {
            ItemStack s = mc.thePlayer.inventory.armorInventory[i];
            if (s == null) continue;
            GlStateManager.color(1F, 1F, 1F, 1F);
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(s, 4, y);
            RenderHelper.disableStandardItemLighting();
            if (s.isItemStackDamageable())
                mc.fontRendererObj.drawStringWithShadow("" + (s.getMaxDamage() - s.getItemDamage()), 24, y + 4, 0xFFFFFF);
            y += 18;
        }
    }

    static class Menu extends GuiScreen {
        @Override
        public void initGui() {
            for (int i = 0; i < NAMES.length; i++)
                buttonList.add(new GuiButton(i, width / 2 - 100, height / 2 - 60 + i * 24, label(i)));
        }
        static String label(int i) { return NAMES[i] + ": " + (on[i] ? "ON" : "OFF"); }
        @Override
        protected void actionPerformed(GuiButton b) throws IOException {
            on[b.id] = !on[b.id];
            b.displayString = label(b.id);
            cfg.get("general", NAMES[b.id], false).set(on[b.id]);
            cfg.save();
        }
        @Override
        public void drawScreen(int x, int y, float t) {
            drawDefaultBackground();
            drawCenteredString(fontRendererObj, "MI MOD", width / 2, height / 2 - 80, 0xFFFFFF);
            super.drawScreen(x, y, t);
        }
        @Override
        public boolean doesGuiPauseGame() { return false; }
    }
}
