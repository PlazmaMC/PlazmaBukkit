package org.plazmamc.plazma;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.papermc.paper.ServerBuildInfo;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/**
 * bStats collects some data for plugin authors.
 * <p>
 * Check out <a href="https://bstats.org/">https://bstats.org/</a> to learn more about bStats!
 */
@NullMarked
public final class Metrics {

    /**
     * The version of this bStats class
     */
    public static final byte B_STATS_VERSION = 1;

    /**
     * The url to which the data is sent
     */
    private static final String URL = "https://bstats.org/submitData/server-implementation";

    /**
     * Executor service for requests.
     * We use a separate executor service because the Bukkit scheduler is affected by server lags.
     */
    private static final ScheduledExecutorService SCHEDULER = Executors.newScheduledThreadPool(1);

    /**
     * The logger for the failed requests.
     */
    private static @Nullable Logger LOGGER;

    /**
     * The uuid of the server
     */
    private final String serverUUID;

    /**
     * A list with all custom charts
     */
    private final List<Chart> charts = new ArrayList<>();

    /**
     * Class constructor.
     *
     * @param serverUUID The uuid of the server.
     */
    Metrics(final String serverUUID) {
        this.serverUUID = serverUUID;

        // Start submitting the data
        startSubmitting();
    }

    /**
     * Adds a custom chart.
     *
     * @param chart The chart to add.
     */
    public void addCustomChart(Chart chart) {
        charts.add(chart);
    }

    /**
     * Starts the Scheduler which submits our data every 30 minutes.
     */
    private void startSubmitting() {
        // Many servers tend to restart at a fixed time at xx:00 which causes an uneven distribution of requests on the
        // bStats backend. To circumvent this problem, we introduce some randomness into the initial and second delay.
        // WARNING: You must not modify any part of this Metrics class, including the submit delay or frequency!
        // WARNING: Modifying this code will get your plugin banned on bStats. Just don't do it!
        long initialDelay = (long) (1000 * 60 * (3 + Math.random() * 3));
        long secondDelay = (long) (1000 * 60 * (Math.random() * 30));
        SCHEDULER.schedule(this::submitData, initialDelay, TimeUnit.MILLISECONDS);
        SCHEDULER.scheduleAtFixedRate(this::submitData, initialDelay + secondDelay, 1000 * 60 * 30, TimeUnit.MILLISECONDS);
    }

    /**
     * Gets the plugin specific data.
     *
     * @return The plugin specific data.
     */
    private JsonObject getPluginData() {
        JsonObject data = new JsonObject();

        data.addProperty("pluginName", ServerBuildInfo.buildInfo().brandName()); // Append the name of the server software
        JsonArray customCharts = new JsonArray();
        for (Chart customChart : charts) {
            // Add the data of the custom charts
            JsonObject chart = customChart.getRequestJsonObject();
            if (chart == null) { // If the chart is null, we skip it
                continue;
            }
            customCharts.add(chart);
        }
        data.add("customCharts", customCharts);

        return data;
    }

    /**
     * Gets the server specific data.
     *
     * @return The server specific data.
     */
    private JsonObject getServerData() {
        // OS specific data
        String osName = System.getProperty("os.name");
        String osArch = System.getProperty("os.arch");
        String osVersion = System.getProperty("os.version");
        int coreCount = Runtime.getRuntime().availableProcessors();

        JsonObject data = new JsonObject();

        data.addProperty("serverUUID", serverUUID);

        data.addProperty("osName", osName);
        data.addProperty("osArch", osArch);
        data.addProperty("osVersion", osVersion);
        data.addProperty("coreCount", coreCount);

        return data;
    }

    /**
     * Collects the data and sends it afterwards.
     */
    private void submitData() {
        if (MinecraftServer.getServer().hasStopped()) {
            SCHEDULER.shutdown();
            return;
        }

        final JsonObject data = getServerData();

        JsonArray pluginData = new JsonArray();
        pluginData.add(getPluginData());
        data.add("plugins", pluginData);

        try {
            // We are still in the Thread of the timer, so nothing get blocked :)
            send(data);
        } catch (Exception e) {
            // Something went wrong! :(
            if (LOGGER != null) {
                LOGGER.log(Level.WARNING, "Could not submit data to bStats", e);
            }
        }
    }

    /**
     * Sends the data to the bStats server.
     *
     * @param data The data to send.
     * @throws IOException If the request failed.
     */
    @SuppressWarnings("deprecation")
    private static void send(final JsonObject data) throws IOException {
        final HttpsURLConnection connection = (HttpsURLConnection) new URL(URL).openConnection();

        // Compress the data to save bandwidth
        byte[] compressedData = compress(data.toString());

        // Add headers
        connection.setRequestMethod("POST");
        connection.addRequestProperty("Accept", "application/json");
        connection.addRequestProperty("Connection", "close");
        connection.addRequestProperty("Content-Encoding", "gzip"); // We gzip our request
        connection.addRequestProperty("Content-Length", String.valueOf(compressedData.length));
        connection.setRequestProperty("Content-Type", "application/json"); // We send our data in JSON format
        connection.setRequestProperty("User-Agent", "MC-Server/" + B_STATS_VERSION);

        // Send data
        connection.setDoOutput(true);
        DataOutputStream outputStream = new DataOutputStream(connection.getOutputStream());
        outputStream.write(compressedData);
        outputStream.flush();
        outputStream.close();

        connection.getInputStream().close(); // We don't care about the response - Just send our data :)
    }

    /**
     * Gzips the given String.
     *
     * @param str The string to gzip.
     * @return The gzipped String.
     * @throws IOException If the compression failed.
     */
    private static byte[] compress(final String str) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        GZIPOutputStream gzip = new GZIPOutputStream(outputStream);
        gzip.write(str.getBytes(StandardCharsets.UTF_8));
        gzip.close();
        return outputStream.toByteArray();
    }

    /**
     * Represents a custom chart.
     */
    public static abstract class Chart {

        // The id of the chart
        final String chartId;

        /**
         * Class constructor.
         *
         * @param chartId The id of the chart.
         */
        @Contract(pure = true)
        protected Chart(final String chartId) {
            this.chartId = chartId;
        }

        @Nullable
        private JsonObject getRequestJsonObject() {
            JsonObject chart = new JsonObject();
            chart.addProperty("chartId", chartId);
            try {
                final JsonObject data = getChartData();
                if (data == null) { // If the data is null, we skip the chart
                    return null;
                }
                chart.add("data", data);
            } catch (Throwable t) {
                if (LOGGER != null) {
                    LOGGER.log(Level.WARNING, "Failed to get data for custom chart with id " + chartId, t);
                }
                return null;
            }
            return chart;
        }

        @Nullable
        protected abstract JsonObject getChartData() throws Exception;

        /**
         * Represents a custom simple pie.
         */
        public static class SimplePie extends Chart {
            private final Callable<@Nullable String> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public SimplePie(final String chartId, final Callable<@Nullable String> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                final String value = callable.call();
                if (value == null || value.isEmpty()) return null; // Null = skip the chart

                JsonObject data = new JsonObject();
                data.addProperty("value", value);
                return data;
            }
        }

        /**
         * Represents a custom advanced pie.
         */
        public static class AdvancedPie extends Chart {

            private final Callable<@Nullable Map<String, Integer>> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public AdvancedPie(String chartId, Callable<@Nullable Map<String, Integer>> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                final Map<String, Integer> map = callable.call();
                if (map == null || map.isEmpty()) return null; // Null = skip the chart

                JsonObject values = new JsonObject();
                boolean allSkipped = true;
                for (final Map.Entry<String, Integer> entry : map.entrySet()) {
                    if (entry.getValue() == 0) {
                        continue; // Skip this invalid
                    }
                    allSkipped = false;
                    values.addProperty(entry.getKey(), entry.getValue());
                }
                if (allSkipped) return null; // Null = skip the chart

                JsonObject data = new JsonObject();
                data.add("values", values);
                return data;
            }
        }

        /**
         * Represents a custom drilldown pie.
         */
        public static class DrilldownPie extends Chart {
            private final Callable<@Nullable Map<String, Map<String, Integer>>> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public DrilldownPie(String chartId, Callable<@Nullable Map<String, Map<String, Integer>>> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            public JsonObject getChartData() throws Exception {
                final Map<String, Map<String, Integer>> map = callable.call();
                if (map == null || map.isEmpty()) return null; // Null = skip the chart

                JsonObject values = new JsonObject();
                boolean reallyAllSkipped = true;
                for (Map.Entry<String, Map<String, Integer>> entryValues : map.entrySet()) {
                    JsonObject value = new JsonObject();
                    boolean allSkipped = true;
                    for (Map.Entry<String, Integer> valueEntry : map.get(entryValues.getKey()).entrySet()) {
                        value.addProperty(valueEntry.getKey(), valueEntry.getValue());
                        allSkipped = false;
                    }
                    if (!allSkipped) {
                        reallyAllSkipped = false;
                        values.add(entryValues.getKey(), value);
                    }
                }
                if (reallyAllSkipped) {
                    // Null = skip the chart
                    return null;
                }

                JsonObject data = new JsonObject();
                data.add("values", values);
                return data;
            }
        }

        /**
         * Represents a custom single line chart.
         */
        public static class SingleLineChart extends Chart {
            private final Callable<Integer> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public SingleLineChart(String chartId, Callable<Integer> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                final int value = callable.call();
                if (value == 0) return null; // Null = skip the chart

                JsonObject data = new JsonObject();
                data.addProperty("value", value);
                return data;
            }
        }

        /**
         * Represents a custom multi line chart.
         */
        public static class MultiLineChart extends Chart {

            private final Callable<@Nullable Map<String, Integer>> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public MultiLineChart(String chartId, Callable<@Nullable Map<String, Integer>> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                final Map<String, Integer> map = callable.call();
                if (map == null || map.isEmpty()) return null; // Null = skip the chart

                JsonObject values = new JsonObject();
                boolean allSkipped = true;
                for (final Map.Entry<String, Integer> entry : map.entrySet()) {
                    if (entry.getValue() == 0) {
                        continue; // Skip this invalid
                    }
                    allSkipped = false;
                    values.addProperty(entry.getKey(), entry.getValue());
                }
                if (allSkipped) return null; // Null = skip the chart

                JsonObject data = new JsonObject();
                data.add("values", values);
                return data;
            }

        }

        /**
         * Represents a custom simple bar chart.
         */
        public static class SimpleBarChart extends Chart {
            private final Callable<@Nullable Map<String, Integer>> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public SimpleBarChart(String chartId, Callable<@Nullable Map<String, Integer>> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                final Map<String, Integer> map = callable.call();
                if (map == null || map.isEmpty()) return null; // Null = skip the chart

                JsonObject values = new JsonObject();
                for (Map.Entry<String, Integer> entry : map.entrySet()) {
                    JsonArray categoryValues = new JsonArray();
                    categoryValues.add(entry.getValue());
                    values.add(entry.getKey(), categoryValues);
                }

                JsonObject data = new JsonObject();
                data.add("values", values);
                return data;
            }

        }

        /**
         * Represents a custom advanced bar chart.
         */
        public static class AdvancedBarChart extends Chart {

            private final Callable<@Nullable Map<String, int[]>> callable;

            /**
             * Class constructor.
             *
             * @param chartId  The id of the chart.
             * @param callable The callable which is used to request the chart data.
             */
            public AdvancedBarChart(String chartId, Callable<@Nullable Map<String, int[]>> callable) {
                super(chartId);
                this.callable = callable;
            }

            @Override
            @Nullable
            protected JsonObject getChartData() throws Exception {
                Map<String, int[]> map = callable.call();
                if (map == null || map.isEmpty()) return null; // Null = skip the chart

                JsonObject values = new JsonObject();
                boolean allSkipped = true;
                for (Map.Entry<String, int[]> entry : map.entrySet()) {
                    if (entry.getValue().length == 0) {
                        continue; // Skip this invalid
                    }
                    allSkipped = false;
                    JsonArray categoryValues = new JsonArray();
                    for (int categoryValue : entry.getValue()) {
                        categoryValues.add(categoryValue);
                    }
                    values.add(entry.getKey(), categoryValues);
                }
                if (allSkipped) return null; // Null = skip the chart

                final JsonObject data = new JsonObject();
                data.add("values", values);
                return data;
            }

        }
    }

    public static final class PlazmaMetrics {
        public static void startMetrics() {
            File configFile = new File((File) MinecraftServer.getServer().options.valueOf("plugins"), "bStats/config.yml");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);

            final String serverUUID;
            if (!config.isSet("serverUuid")) {
                // Add default values
                config.addDefault("enabled", true);
                // Every server gets it's unique random id.
                serverUUID = UUID.randomUUID().toString();
                config.addDefault("serverUuid", serverUUID);
                // Should failed request be logged?
                config.addDefault("logFailedRequests", false);

                // Inform the server owners about bStats
                config.options().setHeader(List.of(
                    "bStats collects some data for plugin authors like how many servers are using their plugins.",
                    "To honor their work, you should not disable it.",
                    "This has nearly no effect on the server performance!",
                    "Check out https://bStats.org/ to learn more :)"
                )).copyDefaults(true);

                try {
                    config.save(configFile);
                } catch (IOException ignored) {
                }
            } else {
                serverUUID = Objects.requireNonNull(config.getString("serverUuid"));
            }

            if (!config.getBoolean("enabled", true)) {
                return;
            }

            Metrics.LOGGER = config.getBoolean("logFailedRequests", false) ? Bukkit.getLogger() : null;
            final Metrics metrics = new Metrics(serverUUID);

            metrics.addCustomChart(new Chart.SimplePie("minecraft_version", () -> {
                final String version = Bukkit.getVersion();
                return version.substring(version.indexOf("MC: ") + 4, version.length() - 1);
            }));

            metrics.addCustomChart(new Chart.SingleLineChart("players", () -> Bukkit.getOnlinePlayers().size()));
            metrics.addCustomChart(new Chart.SimplePie("online_mode", () -> Bukkit.getOnlineMode() ? "online" : (io.papermc.paper.configuration.GlobalConfiguration.get().proxies.isProxyOnlineMode() ? "bungee" : "offline"))); // Purpur - Purpur config files
            metrics.addCustomChart(new Chart.SimplePie("plazma_version", () -> (org.bukkit.craftbukkit.Main.class.getPackage().getImplementationVersion() != null) ? org.bukkit.craftbukkit.Main.class.getPackage().getImplementationVersion() : "unknown")); // Purpur - Purpur config files // Plazma - Rebrand

            // Plazma start - Add more metrics information
            metrics.addCustomChart(new Chart.DrilldownPie("java_version", () -> {
                final String javaVersion = System.getProperty("java.version");

                // http://openjdk.java.net/jeps/223
                // Java decided to change their versioning scheme and in doing so modified the java.version system
                // property to return $major[.$minor][.$security][-ea], as opposed to 1.$major.0_$identifier
                // we can handle pre-9 by checking if the "major" is equal to "1", otherwise, 9+
                String majorVersion = javaVersion.split("\\.")[0];
                String release;

                if (majorVersion.equals("1")) {
                    release = "Java " + javaVersion.substring(0, javaVersion.lastIndexOf('.'));
                } else {
                    // of course, it really wouldn't be all that simple if they didn't add a quirk, now would it
                    // valid strings for the major may potentially include values such as -ea to deannotate a pre release
                    Matcher versionMatcher = Pattern.compile("\\d+").matcher(majorVersion);
                    if (versionMatcher.find()) {
                        majorVersion = versionMatcher.group(0);
                    }
                    release = "Java " + majorVersion;
                }

                return Collections.singletonMap(release, Collections.singletonMap(javaVersion, 1));
            }));

            metrics.addCustomChart(new Chart.DrilldownPie("legacy_plugins", () -> {
                int legacy = (int) Arrays.stream(Bukkit.getPluginManager().getPlugins()).filter(p -> CraftMagicNumbers.isLegacy(p.getDescription())).count();
                Map<String, Integer> entry = Collections.singletonMap(String.valueOf(legacy), 1);

                if (legacy == 0) return Collections.singletonMap("0 \uD83D\uDE0E", entry); // :sunglasses:
                else if (legacy <= 5) return Collections.singletonMap("1-5", entry);
                else if (legacy <= 10) return Collections.singletonMap("6-10", entry);
                else if (legacy <= 25) return Collections.singletonMap("11-25", entry);
                else if (legacy <= 50) return Collections.singletonMap("26-50", entry);
                else if (legacy <= 100) return Collections.singletonMap("51-100 \uD83D\uDE2D", entry); // :cry:
                else return Collections.singletonMap("101+ \uD83D\uDC80", entry); // :skull:
            }));

            metrics.addCustomChart(new Chart.DrilldownPie("datapacks", () -> {
                int datapacks = Bukkit.getDatapackManager().getEnabledPacks().size();
                Map<String, Integer> entry = Collections.singletonMap(String.valueOf(datapacks), 1);

                if (datapacks == 0) return Collections.singletonMap("0", entry);
                else if (datapacks <= 5) return Collections.singletonMap("1-5", entry);
                else if (datapacks <= 10) return Collections.singletonMap("6-10", entry);
                else if (datapacks <= 25) return Collections.singletonMap("11-25", entry);
                else if (datapacks <= 50) return Collections.singletonMap("26-50", entry);
                else if (datapacks <= 100) return Collections.singletonMap("51+", entry);
                else return Collections.singletonMap("101+ \uD83D\uDE2E", entry);
            }));

            metrics.addCustomChart(new Chart.DrilldownPie("plugins", () -> {
                int pluginCount = Arrays.stream(Bukkit.getPluginManager().getPlugins()).filter(Plugin::isEnabled).toList().size();
                Map<String, Integer> entry = Collections.singletonMap(String.valueOf(pluginCount), 1);

                if (pluginCount == 0) return Collections.singletonMap("0", entry);
                else if (pluginCount <= 5) return Collections.singletonMap("1-5", entry);
                else if (pluginCount <= 10) return Collections.singletonMap("6-10", entry);
                else if (pluginCount <= 25) return Collections.singletonMap("11-25", entry);
                else if (pluginCount <= 50) return Collections.singletonMap("26-50", entry);
                else if (pluginCount <= 100) return Collections.singletonMap("51-100", entry);
                else return Collections.singletonMap("101+ \uD83D\uDE2E", entry);
            }));

            metrics.addCustomChart(new Chart.DrilldownPie("disabled_plugins", () -> {
                int disabled = Arrays.stream(Bukkit.getPluginManager().getPlugins()).filter(it -> !it.isEnabled()).toList().size();
                Map<String, Integer> entry = Collections.singletonMap(String.valueOf(disabled), 1);

                if (disabled == 0) return Collections.singletonMap("0 \uD83D\uDE0E", entry); // :sunglasses:
                else if (disabled <= 5) return Collections.singletonMap("1-5", entry);
                else if (disabled <= 10) return Collections.singletonMap("6-10", entry);
                else if (disabled <= 25) return Collections.singletonMap("11-25", entry);
                else if (disabled <= 50) return Collections.singletonMap("26-50", entry);
                else if (disabled <= 100) return Collections.singletonMap("51-100 \uD83D\uDE2D", entry); // :cry:
                else return Collections.singletonMap("101+ \uD83D\uDC80", entry); // :skull:
            }));
            // Plazma end - Add more metrics information
        }
    }
}
