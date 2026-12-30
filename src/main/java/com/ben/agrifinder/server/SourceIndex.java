package com.ben.agrifinder.server;

import com.google.gson.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ben.agrifinder.AgriFinderMod;
import java.util.*;

/** Best-effort datapack index. Every resource is parsed independently so one broken datapack entry cannot poison the index. */
@Mod.EventBusSubscriber(modid=AgriFinderMod.MODID)
public final class SourceIndex {
 public record LootSource(String kind,String label,String refId,double chance,String detail) {}
 private static volatile Map<String,List<LootSource>> byItem=Map.of();
 private static volatile Map<String,Set<String>> byTable=Map.of();
 private static volatile long generation;
 private SourceIndex(){}
 @SubscribeEvent public static void onReload(AddReloadListenerEvent e){ e.addListener(new SimplePreparableReloadListener<Void>() { @Override protected Void prepare(ResourceManager manager, ProfilerFiller profiler){ rebuild(manager); return null; } @Override protected void apply(Void value, ResourceManager manager, ProfilerFiller profiler){} }); }
 @SubscribeEvent public static void onStarted(ServerStartedEvent e){try{rebuild(e.getServer().getResourceManager());}catch(Throwable ignored){}}
 public static void rebuild(ResourceManager manager){Map<String,List<LootSource>> itemMap=new HashMap<>();Map<String,Set<String>> tableItems=new HashMap<>();Map<String,ResourceLocation> tables=new HashMap<>();
  try { manager.listResources("loot_tables",p->p.getPath().endsWith(".json")).forEach((file,res)->{try{String path=file.getPath();String rel=path.substring("loot_tables/".length(),path.length()-5);String table=new ResourceLocation(file.getNamespace(),rel).toString();JsonObject root=JsonParser.parseString(new String(res.open().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();Set<String> items=new HashSet<>();walkLoot(root,items);tableItems.put(table,items);tables.put(table,file);}catch(Throwable ignored){}}); }catch(Throwable ignored){}
  for(var en:tableItems.entrySet()){String table=en.getKey();String kind=classify(table);if(kind==null)continue;String label=label(table,kind);for(String item:en.getValue()) itemMap.computeIfAbsent(item,k->new ArrayList<>()).add(new LootSource(kind,label,table,estimateChance(table,item),"Datapack loot table; estimated presence chance, not exact roll probability."));}
  // Vanilla trade source index (vanilla trades are deterministic enough to describe the source family; exact offers depend on level and random offer selection).
  addTrade(itemMap,"minecraft:emerald","Villager trades","minecraft:farmer","Vanilla farmer trades; offer/level dependent.");
  addTrade(itemMap,"minecraft:emerald","Villager trades","minecraft:librarian","Vanilla librarian trades; offer/level dependent.");
  Map<String,List<LootSource>> frozen=new HashMap<>();itemMap.forEach((k,v)->{v.sort(Comparator.comparing(LootSource::kind).thenComparing(LootSource::label));frozen.put(k,List.copyOf(v));});Map<String,Set<String>> fi=new HashMap<>();tableItems.forEach((k,v)->fi.put(k,Set.copyOf(v)));byItem=Map.copyOf(frozen);byTable=Map.copyOf(fi);generation++;
 }
 private static void addTrade(Map<String,List<LootSource>> m,String item,String label,String ref,String detail){m.computeIfAbsent(item,k->new ArrayList<>()).add(new LootSource("villager",label,ref,0.0,detail));}
 private static void walkLoot(JsonElement el,Set<String> out){if(el==null||el.isJsonNull())return;if(el.isJsonArray()){for(JsonElement x:el.getAsJsonArray())walkLoot(x,out);return;}if(!el.isJsonObject())return;JsonObject o=el.getAsJsonObject();if(o.has("name")&&o.get("name").isJsonPrimitive()){String n=o.get("name").getAsString();if(n.contains(":"))out.add(n);}for(var e:o.entrySet())if(e.getValue().isJsonObject()||e.getValue().isJsonArray())walkLoot(e.getValue(),out);}
 private static String classify(String id){String p=id.toLowerCase(Locale.ROOT);if(p.contains("gameplay/fishing")||p.contains("fishing/"))return "fishing";if(p.contains("archaeology")||p.contains("suspicious"))return "archaeology";if(p.contains("entities/")||p.contains("entity/"))return "mob";if(p.contains("chests/")||p.contains("chest/"))return "chest";return null;}
 private static String label(String id,String kind){String s=id.replace("minecraft:chests/","").replace("minecraft:entities/","").replace("minecraft:gameplay/","").replace("minecraft:fishing/","").replace('_',' ');return switch(kind){case "chest"->"Chest: "+title(s);case "mob"->"Mob drop: "+title(s);case "fishing"->"Fishing: "+title(s);case "archaeology"->"Archaeology: "+title(s);default->title(s);};}
 private static String title(String s){String[] a=s.split("[ /]");StringBuilder b=new StringBuilder();for(String x:a){if(x.isEmpty())continue;if(b.length()>0)b.append(' ');b.append(Character.toUpperCase(x.charAt(0))).append(x.substring(1));}return b.toString();}
 private static double estimateChance(String table,String item){if(table.contains("entities/"))return .25;if(table.contains("fishing"))return .1;if(table.contains("chests/"))return .15;if(table.contains("archaeology"))return .1;return 0;}
 public static List<LootSource> sources(String itemId){return byItem.getOrDefault(itemId,List.of());}
 public static Set<String> itemsForTable(String table){return byTable.getOrDefault(table,Set.of());}
 public static long generation(){return generation;}
 public static boolean hasLootTable(String table){return byTable.containsKey(table);}
 public static boolean targetInLootTable(String table,String item){return byTable.getOrDefault(table,Set.of()).contains(item);}
 public static String mobEntityFromTable(String table){String p=table;int i=p.indexOf("entities/");if(i>=0)return p.substring(i+9);return p;}
 public static boolean isLikelyPlant(String id){String s=id.toLowerCase(Locale.ROOT);return s.contains("carrot")||s.contains("potato")||s.contains("wheat")||s.contains("crop")||s.contains("seed")||s.contains("berry")||s.contains("flower")||s.contains("mushroom")||s.contains("sapling")||s.contains("fruit")||s.contains("leaves")||s.contains("plant");}
}
