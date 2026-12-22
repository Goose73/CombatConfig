package uk.goose.combatconfig;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.io.IOException;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.Commands.argument;

final class CommandRegistrar {
    private static boolean admin(CommandSourceStack source){return !CombatConfigMod.config().permissions.operatorOnly||Commands.LEVEL_GAMEMASTERS.check(source.permissions());}
    private static int ok(CommandSourceStack source,String message){source.sendSuccess(()->Component.literal(message),false);return 1;}
    private static int fail(CommandSourceStack source,Exception e){source.sendFailure(Component.literal("CombatConfig: "+safe(e)));return 0;}
    private static String safe(Exception e){return e instanceof IOException?"File operation failed; see server log.":String.valueOf(e.getMessage());}
    @FunctionalInterface private interface Action{String run()throws Exception;}
    private static int perform(CommandSourceStack source,Action action){try{return ok(source,action.run());}catch(Exception e){CombatConfigMod.LOGGER.warn("CombatConfig command failed: {}",e.getClass().getSimpleName());return fail(source,e);}}
    private static String help(){return "/combatconfig help|status|version; admin: reload, get, set, tag, untag, bypass, debug, report, checkupdates, history, backup, restore";}
    private static LiteralArgumentBuilder<CommandSourceStack> restricted(String name){return literal(name).requires(CommandRegistrar::admin);}
    private static ServerPlayer player(CommandContext<CommandSourceStack> c)throws CommandSyntaxException{return EntityArgument.getPlayer(c,"player");}
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root=literal("combatconfig").executes(c->ok(c.getSource(),help()));
        root.then(literal("help").executes(c->ok(c.getSource(),help())));
        root.then(literal("status").executes(c->ok(c.getSource(),CombatConfigMod.status())));
        root.then(literal("version").executes(c->ok(c.getSource(),CombatConfigMod.VERSION)));
        root.then(restricted("reload").executes(c->perform(c.getSource(),()->{CombatConfigMod.manager.reload(c.getSource().getTextName());return "Configuration validated and reloaded.";})));
        root.then(restricted("get").then(argument("setting",StringArgumentType.word()).suggests((c,b)->{CombatConfigMod.manager.keys().stream().filter(s->s.startsWith(b.getRemaining())).forEach(b::suggest);return b.buildFuture();}).executes(c->perform(c.getSource(),()->CombatConfigMod.manager.get(StringArgumentType.getString(c,"setting"))))));
        root.then(restricted("set").then(argument("setting",StringArgumentType.word()).suggests((c,b)->{CombatConfigMod.manager.keys().stream().filter(s->s.startsWith(b.getRemaining())).forEach(b::suggest);return b.buildFuture();}).then(argument("value",StringArgumentType.greedyString()).executes(c->perform(c.getSource(),()->{CombatConfigMod.manager.set(StringArgumentType.getString(c,"setting"),StringArgumentType.getString(c,"value"),c.getSource().getTextName());return "Setting validated and saved.";})))));
        root.then(restricted("tag").then(argument("player",EntityArgument.player()).executes(c->perform(c.getSource(),()->{ServerPlayer p=player(c);CombatConfigMod.tag(p,true);return "Combat timer set for "+p.getName().getString();}))));
        root.then(restricted("untag").then(argument("player",EntityArgument.player()).executes(c->perform(c.getSource(),()->{ServerPlayer p=player(c);CombatConfigMod.untag(p);return "Combat timer cleared for "+p.getName().getString();}))));
        root.then(restricted("bypass").then(argument("player",EntityArgument.player()).executes(c->perform(c.getSource(),()->{ServerPlayer p=player(c);if(!CombatConfigMod.config().permissions.enableBypass)throw new IllegalArgumentException("Bypass disabled by configuration");boolean v=CombatConfigMod.STATE.toggleBypass(p.getUUID());return "Bypass "+(v?"enabled":"disabled")+" for "+p.getName().getString();}))));
        root.then(restricted("debug").executes(c->perform(c.getSource(),()->{boolean v=!CombatConfigMod.config().debug;CombatConfigMod.manager.set("debug",Boolean.toString(v),c.getSource().getTextName());return "Debug "+v;})));
        root.then(restricted("backup").executes(c->perform(c.getSource(),()->"Backup saved: "+CombatConfigMod.manager.backup())));
        root.then(restricted("restore").then(argument("backup",StringArgumentType.word()).suggests((c,b)->{try{CombatConfigMod.manager.backupNames().stream().filter(s->s.startsWith(b.getRemaining())).forEach(b::suggest);}catch(IOException ignored){}return b.buildFuture();}).executes(c->perform(c.getSource(),()->{CombatConfigMod.manager.restore(StringArgumentType.getString(c,"backup"),c.getSource().getTextName());return "Backup validated and restored.";}))));
        root.then(restricted("history").executes(c->perform(c.getSource(),()->{var lines=CombatConfigMod.manager.history();return lines.isEmpty()?"No configuration changes recorded.":String.join("\n",lines);})));
        root.then(restricted("report").executes(c->ok(c.getSource(),CombatConfigMod.reports.submit(CombatConfigMod.config(),ReportService.Category.MANUAL,CombatConfigMod.manualReportBody()))));
        root.then(restricted("checkupdates").executes(c->ok(c.getSource(),CombatConfigMod.reports.checkUpdates(CombatConfigMod.config(),result->c.getSource().getServer().execute(()->ok(c.getSource(),result))))));
        dispatcher.register(root);
    }
}
