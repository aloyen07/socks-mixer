package ru.aloyenz.socksmixer.config;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class SplitTunnelingRulesConfig {

    @SerializedName("strategy")
    public Strategy strategy = Strategy.NONE;

    /** All non-ruled sites should be redirected at this proxy */
    @SerializedName("default_proxy_id")
    public int defaultProxyId = 0;

    @SerializedName("rules")
    public List<SplitTunnelingRule> rules = new ArrayList<>();

    public static class SplitTunnelingRule {

        @SerializedName("sites")
        public List<SiteURL> sites = new ArrayList<>();

        /** All sites in this rule should be redirected at this proxy */
        @SerializedName("proxy_id")
        public int proxyId;

        public boolean matches(String host, String ip, int port) {
            for (SiteURL site : sites) {
                boolean hostMatches =
                        Objects.equals(host, site.host) ||
                        Objects.equals(ip, site.host);
                boolean portMatches = (site.port == null) || (site.port == port);

                if (hostMatches && portMatches) {
                    return true;
                }
            }

            return false;
        }

    }

    public static class SiteURL {

        @SerializedName("host")
        public String host;

        @SerializedName("port")
        public Integer port;

    }

    public enum Strategy {

        /** Does not split tunneling */
        NONE,
        /** Process split tunneling */
        ENABLED;
    }
}
