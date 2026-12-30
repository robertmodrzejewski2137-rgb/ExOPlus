package pl.exoplus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
import java.nio.file.*;

/** Dostęp do ustawień ExoClienta przez refleksję. */
public class Exo {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("exo-profiles"); }

    static Object cfg() throws Exception { return Class.forName("pl.tracers.TracersMod").getField("cfg").get(null); }

    public static Object get(String name) {
        try { Object c = cfg(); Field f = c.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(c); }
        catch (Exception e) { return null; }
    }
    public static boolean on(String name) { return Boolean.TRUE.equals(get(name)); }
    public static void set(String name, Object value) {
        try { Object c = cfg(); Field f = c.getClass().getDeclaredField(name); f.setAccessible(true); f.set(c, value); }
        catch (Exception e) { e.printStackTrace(); }
    }
    public static void save() {
        try { Object c = cfg(); Method m = c.getClass().getDeclaredMethod("save"); m.setAccessible(true); m.invoke(c); }
        catch (Exception e) { e.printStackTrace(); }
    }
    public static boolean airStuck() {
        try { Field f = Class.forName("pl.tracers.AirStuck").getDeclaredField("active"); f.setAccessible(true); return f.getBoolean(null); }
        catch (Exception e) { return false; }
    }
    public static String export() {
        try { return GSON.toJson(cfg()); } catch (Exception e) { return ""; }
    }
    /** Kopiuje wartości z JSON-a do działającego configu. */
    public static boolean load(String json) {
        try {
            Object c = cfg();
            var obj = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            for (Field f : c.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !obj.has(f.getName())) continue;
                f.setAccessible(true);
                Object v = GSON.fromJson(obj.get(f.getName()), f.getGenericType());
                if (v != null) f.set(c, v);
            }
            save();
            return true;
        } catch (Exception e) { return false; }
    }
    public static void saveProfile(int n) {
        try { Files.createDirectories(dir()); Files.writeString(dir().resolve("profil" + n + ".json"), export()); }
        catch (Exception e) { e.printStackTrace(); }
    }
    public static boolean loadProfile(int n) {
        try { return load(Files.readString(dir().resolve("profil" + n + ".json"))); }
        catch (Exception e) { return false; }
    }
}
