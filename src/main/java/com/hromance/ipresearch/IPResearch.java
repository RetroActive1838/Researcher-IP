
package com.hromance.ipresearch;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.minecraft.commands.Commands.*;

public class IPResearch implements ModInitializer {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
            dispatcher.register(literal("ip-detect")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
                .then(argument("ip", StringArgumentType.word())
                    .executes(context -> {
                        String ip = StringArgumentType.getString(context, "ip");

                        if (!ip.matches("^[0-9a-fA-F:.]+$")) {
                            context.getSource().sendFailure(
                                Component.literal("Invalid IP address."));
                            return 0;
                        }

                        context.getSource().sendSuccess(
                            () -> Component.literal("Looking up " + ip + "..."), false);

                        Thread.startVirtualThread(() -> lookup(ip, context.getSource()));
                        return 1;
                    })
                )
            )
        );
    }

    private static void lookup(String ip, net.minecraft.commands.CommandSourceStack source) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://ipwho.is/" + ip))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

            String body = HTTP.send(request, HttpResponse.BodyHandlers.ofString()).body();

            if (body.contains("\"success\":false")) {
                source.sendFailure(Component.literal("IP lookup failed."));
                return;
            }

            String country = field(body, "country");
            String region = field(body, "region");
            String city = field(body, "city");

            source.sendSuccess(() -> Component.literal(
                "IP-Research Results\nIP: " + ip +
                "\nCountry: " + country +
                "\nRegion: " + region +
                "\nCity: " + city
            ), false);

        } catch (Exception e) {
            source.sendFailure(Component.literal("IP lookup service unavailable."));
        }
    }

    private static String field(String json, String key) {
        Matcher matcher = Pattern.compile(
            "\"" + key + "\"\\s*:\\s*\"([^\"]*)\""
        ).matcher(json);
        return matcher.find() ? matcher.group(1) : "Unknown";
    }
}
