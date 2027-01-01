package com.volstik.commandswitch;

import net.minecraft.command.CommandSource;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.lang.reflect.Method;

@Mod("commandswitch")
public class CommandSwitchMod {

    public static final GameRules.RuleKey<GameRules.BooleanValue> COMMAND_SELECTOR =
            registerBooleanRule("CommandSelector", GameRules.Category.MISC, true);

    public static final GameRules.RuleKey<GameRules.BooleanValue> ALLOW_PLAYER_COMMANDS =
            registerBooleanRule("AllowPlayerCommands", GameRules.Category.PLAYER, true);

    public static final GameRules.RuleKey<GameRules.BooleanValue> ALLOW_CREATIVE_COMMANDS =
            registerBooleanRule("AllowCreativeCommands", GameRules.Category.PLAYER, true);

    public static final GameRules.RuleKey<GameRules.BooleanValue> COMMAND_LOG =
            registerBooleanRule("CommandLog", GameRules.Category.CHAT, false);

    private static GameRules.RuleKey<GameRules.BooleanValue> registerBooleanRule(String name, GameRules.Category category, boolean defaultValue) {
        try {
            Method createMethod = ObfuscationReflectionHelper.findMethod(GameRules.BooleanValue.class, "func_223568_b", boolean.class);
            GameRules.RuleType<GameRules.BooleanValue> ruleType = (GameRules.RuleType<GameRules.BooleanValue>) createMethod.invoke(null, defaultValue);
            return GameRules.register(name, category, ruleType);
        } catch (Exception e) {
            throw new RuntimeException("Failed to register gamerule: " + name, e);
        }
    }

    public CommandSwitchMod() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        CommandSource source = event.getParseResults().getContext().getSource();
        MinecraftServer server = source.getServer();
        if (server == null) return;

        GameRules rules = server.getGameRules();
        String rawCommand = event.getParseResults().getReader().getString().trim();
        if (rawCommand.startsWith("/")) {
            rawCommand = rawCommand.substring(1);
        }
        String baseCmd = rawCommand.split(" ")[0].toLowerCase();

        // 1. Блокировка командных блоков при CommandSelector = false
        if (source.getEntity() == null && source.getLevel() != null) {
            if (!rules.getBoolean(COMMAND_SELECTOR)) {
                event.setCanceled(true);
                if (rules.getBoolean(COMMAND_LOG)) {
                    notifyOps(server, "[CommandSwitch] Командный блок заблокирован: /" + baseCmd);
                }
                return;
            }
        }

        // 2. Проверка команд игроков (без OP уровня 2+)
        if (source.getEntity() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) source.getEntity();
            if (!player.hasPermissions(2)) {
                if (!rules.getBoolean(ALLOW_PLAYER_COMMANDS)) {
                    event.setCanceled(true);
                    player.sendMessage(new StringTextComponent(TextFormatting.RED + "Команды игроков отключены правилом AllowPlayerCommands!"), player.getUUID());
                    if (rules.getBoolean(COMMAND_LOG)) {
                        notifyOps(server, "[CommandSwitch] " + player.getName().getString() + " пытался ввести /" + baseCmd);
                    }
                    return;
                }
                if (!rules.getBoolean(ALLOW_CREATIVE_COMMANDS) &&
                        (baseCmd.equals("gamemode") || baseCmd.equals("give") || baseCmd.equals("effect"))) {
                    event.setCanceled(true);
                    player.sendMessage(new StringTextComponent(TextFormatting.RED + "Эта команда отключена правилом AllowCreativeCommands!"), player.getUUID());
                    if (rules.getBoolean(COMMAND_LOG)) {
                        notifyOps(server, "[CommandSwitch] " + player.getName().getString() + " пытался ввести /" + baseCmd);
                    }
                }
            }
        }
    }

    private void notifyOps(MinecraftServer server, String message) {
        StringTextComponent text = new StringTextComponent(TextFormatting.GRAY + message);
        for (ServerPlayerEntity p : server.getPlayerList().getPlayers()) {
            if (p.hasPermissions(2)) {
                p.sendMessage(text, p.getUUID());
            }
        }
    }
}
