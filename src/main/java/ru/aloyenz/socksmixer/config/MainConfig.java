package ru.aloyenz.socksmixer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import org.jetbrains.annotations.Nullable;
import ru.aloyenz.socksmixer.exception.ConfigurationException;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class MainConfig {

    public static MainConfig loadAndSave(File file) throws IOException {

        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        MainConfig config;
        if (file.exists()) {
            try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
                config = gson.fromJson(reader, MainConfig.class);
            }

            config.correctlyLoaded = true;
        } else {
            config = new MainConfig();
            config.user = "User";
            config.password = "Password";

            SocksConfig socksConfig = config.socksProxies.getFirst();
            socksConfig.username = "socksuser";
            socksConfig.password = "sockspassword";
        }

        // Save config back to file (to create default config or update existing one)
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            gson.toJson(config, writer);
        }

        return config;
    }

    public transient boolean correctlyLoaded = false;

    @SerializedName("target_host")
    public String targetHost = "127.0.0.1";

    @SerializedName("target_port")
    public int targetPort = 1082;

    @SerializedName("user")
    public @Nullable String user;

    @SerializedName("password")
    public String password;

    @SerializedName("socks_proxies")
    public List<SocksConfig> socksProxies = List.of(new SocksConfig());

    @SerializedName("split_tunneling_rules")
    public SplitTunnelingRulesConfig splitTunnelingRules = new SplitTunnelingRulesConfig();

    public void checkAll() throws ConfigurationException {
        if (!correctlyLoaded) {
            throw new ConfigurationException("Configuration is created. You need to fill it with correct values and restart the application.");
        }

        if (targetHost == null || targetHost.isEmpty()) {
            throw new ConfigurationException("Target host is empty.");
        }

        if (targetPort < 1 || targetPort > 65535) {
            throw new ConfigurationException("Target port is out of range (1-65535).");
        }

        if (socksProxies == null || socksProxies.isEmpty()) {
            throw new ConfigurationException("No SOCKS-5 proxies configured.");
        }

        for (SocksConfig socksConfig : socksProxies) {
            socksConfig.check();
        }
    }
}
