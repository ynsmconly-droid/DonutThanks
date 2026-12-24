package com.donutthanks;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

import java.util.*;
import java.util.regex.*;

public class DonutThanks implements ClientModInitializer {
    static final String THANKS = "THANK YOU SOO MUCH (:";
    // Matches the whole system line, e.g. "Steve paid you $1.5M"
    static final Pattern PAY = Pattern.compile(
        "^(\\.?[A-Za-z0-9_]{2,16}) paid you \\$ ?([0-9][0-9,]*(?:\\.[0-9]+)?) ?([KMBT]?)\\.?$",
        Pattern.CASE_INSENSITIVE);

    private final Deque<String> queue = new ArrayDeque<>();
    private final Map<String, Long> lastThanked = new HashMap<>();
    private int wait = 0;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) handle(message.getString(), true);
        });

        // Send at most one thank-you every 3 seconds, so you don't get kicked for spam
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (wait > 0) { wait--; return; }
            if (client.player == null || queue.isEmpty()) return;
            client.player.connection.sendCommand("msg " + queue.poll() + " " + THANKS);
            wait = 60;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donutthanks", "effects"),
            (graphics, delta) -> Effects.render(graphics));

        // /thanktest 100m  -> preview only, sends nothing
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(ClientCommandManager.literal("thanktest")
                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                    .executes(ctx -> {
                        String amount = StringArgumentType.getString(ctx, "amount");
                        handle("TestPlayer paid you $" + amount, false);
                        return 1;
                    }))));
    }

    private void handle(String raw, boolean reply) {
        Matcher m = PAY.matcher(raw.replaceAll("§.", "").trim());
        if (!m.matches()) return;
        String name = m.group(1);
        double amount = Double.parseDouble(m.group(2).replace(",", ""));
        switch (m.group(3).toUpperCase(Locale.ROOT)) {
            case "K" -> amount *= 1e3;
            case "M" -> amount *= 1e6;
            case "B" -> amount *= 1e9;
            case "T" -> amount *= 1e12;
        }
        Effects.start(name, "$" + m.group(2) + m.group(3).toUpperCase(Locale.ROOT), amount);

        long now = System.currentTimeMillis();
        if (reply && now - lastThanked.getOrDefault(name, 0L) > 30_000 && queue.size() < 10) {
            lastThanked.put(name, now);
            queue.add(name);
        }
    }
}
