package ru.aloyenz.socksmixer.config;

import com.google.gson.annotations.SerializedName;
import org.jetbrains.annotations.Nullable;
import ru.aloyenz.socksmixer.exception.ConfigurationException;

public class SocksConfig {

    @SerializedName("id")
    public int id = 0;

    @SerializedName("type")
    public Type type = Type.REMOTE;

    @SerializedName("name")
    public String name = "Some proxy";

    @SerializedName("host")
    public String host = "127.0.0.1";

    @SerializedName("port")
    public int port = 1081;

    @SerializedName("username")
    public @Nullable String username;

    @SerializedName("password")
    public @Nullable String password;

    @SerializedName("priority")
    public int priority = 10;

    public void check() throws ConfigurationException {
        if (host == null || host.isEmpty()) {
            throw new ConfigurationException("SOCKS-CFG: Host is empty");
        }

        if (port < 1 || port > 65535) {
            throw new ConfigurationException("SOCKS-CFG: Port " + port + " is out of range (1-65535)");
        }
    }

    public enum Type {

        LOOPBACK,
        REMOTE

    }
}
