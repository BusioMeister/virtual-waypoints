package dev.busio.virtualwaypoints;

import de.flyingfinger.glyphwork.api.Bar;
import de.flyingfinger.glyphwork.api.Button;
import de.flyingfinger.glyphwork.api.Click;
import de.flyingfinger.glyphwork.api.Glyphwork;
import de.flyingfinger.glyphwork.api.Label;
import de.flyingfinger.glyphwork.api.ListView;
import de.flyingfinger.glyphwork.api.Panel;
import de.flyingfinger.glyphwork.api.Scene;
import de.flyingfinger.glyphwork.api.Slider;
import de.flyingfinger.glyphwork.dialog.DialogFactory;
import dev.busio.virtualwaypoints.api.WaypointFeature;
import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.math.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.TileState;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Clickable Glyphwork scenes backed by the existing waypoint service. */
final class GlyphworkWaypointGui implements Listener {
    private static final int PAGE_SIZE = 6;
    private final WaypointService service;
    private final Map<UUID, Draft> drafts = new HashMap<>();
    private final Map<UUID, String> selectedWorld = new HashMap<>();
    private final Map<UUID, Integer> pages = new HashMap<>();
    private final Map<UUID, SignInput> signInputs = new HashMap<>();

    private record SignInput(Location location, Draft draft, Click editor, Consumer<List<Component>> submit) {}

    private static final class Draft {
        String id;
        String name;
        String world;
        double x, y, z;
        int r, g, b;
        WaypointMode mode;
        int background;
        boolean enabled = true;
        Draft(String id, String name, Location loc, WaypointMode mode, WaypointStyle style) {
            this.id=id; this.name=name; world=loc.getWorld().getName();
            x=loc.getX(); y=loc.getY(); z=loc.getZ(); this.mode=mode;
            r=(style.textRgb() >> 16)&255; g=(style.textRgb() >> 8)&255; b=style.textRgb()&255;
            background=style.backgroundArgb();
        }
        int rgb() { return (r<<16)|(g<<8)|b; }
    }

    GlyphworkWaypointGui(WaypointService service) { this.service = service; }

    void open(Player player) {
        clearSignInput(player);
        List<World> worlds = Bukkit.getWorlds();
        if (worlds.isEmpty()) { player.sendMessage("No worlds are available."); return; }
        String worldName = selectedWorld.computeIfAbsent(player.getUniqueId(), id -> player.getWorld().getName());
        if (Bukkit.getWorld(worldName) == null) selectedWorld.put(player.getUniqueId(), worlds.getFirst().getName());
        Glyphwork.get().open(player, listScene());
    }

    private Scene listScene() {
        int top = 32;
        Scene.Builder b = Scene.builder("virtualwaypoints:list",264,top+176).title(Component.text("Waypoint Atlas"));
        b.add(Panel.of(0,top,264,176));
        b.add(Label.of(32,top+15,v -> selectedWorld.getOrDefault(v.player().getUniqueId(), v.player().getWorld().getName()))
                .width(200).shadow(true).color(TextColor.color(0xFFFFFF)));
        b.add(Button.of(8,top+12,16,16).text("‹").tooltip("Previous world").onClick(c -> cycleWorld(c,-1)));
        b.add(Button.of(240,top+12,16,16).text("›").tooltip("Next world").onClick(c -> cycleWorld(c,1)));
        for (int row=0; row<PAGE_SIZE; row++) {
            final int r=row;
            int y=top+35+row*18;
            b.add(Label.of(8,y,v -> rowText(v.player(),r)).width(168).shadow(true)
                    .color(TextColor.color(0xFFFFFF)));
            b.add(Bar.of(184,y,16).height(16).value(v->1).fill(v->rowColor(v.player(),r))
                    .visible(v->rowId(v.player(),r)!=null));
            b.add(Button.of(208,y,32,16).text(v -> rowToggleText(v.player(),r))
                    .tooltip("Toggle this waypoint on or off")
                    .tint(v -> rowToggleColor(v.player(),r)).enabled(v -> rowId(v.player(),r)!=null)
                    .onClick(c -> toggle(c,r)));
            b.add(de.flyingfinger.glyphwork.api.Hitbox.of(8,y,192,16)
                    .tooltip(v -> rowName(v.player(),r))
                    .onClick(c -> edit(c,rowId(c.player(),r))));
        }
        b.add(Button.of(244,top+63,16,16).text("↑").tooltip("Previous page")
                .enabled(v -> page(v.player())>0).onClick(c -> page(c,-1)));
        b.add(Button.of(244,top+87,16,16).text("↓").tooltip("Next page")
                .enabled(v -> page(v.player())+1 < Math.max(1,(worldIds(v.player()).size()+PAGE_SIZE-1)/PAGE_SIZE))
                .onClick(c -> page(c,1)));
        b.add(Label.of(8,top+142,v -> pageLabel(v.player())).width(104)
                .color(TextColor.color(0xFFFFFF)).shadow(true));
        b.add(Button.of(8,top+156,40,16).text("Close").onClick(Click::close));
        b.add(Button.of(52,top+156,40,16).text("Add").tint(TextColor.color(0x3B9B50)).onClick(this::create));
        b.add(Button.of(96,top+156,88,16).text("Delete")
                .tint(TextColor.color(0xA94444)).enabled(v -> !service.personalIds(v.player()).isEmpty())
                .onClick(this::openDeleteSelection));
        b.add(Button.of(192,top+156,64,16).text("Settings").onClick(c -> c.open(settingsScene())));
        List<de.flyingfinger.glyphwork.api.Element> plain=new ArrayList<>();
        plain.add(Label.of(0,0,v -> "Waypoint Atlas · "+selectedWorld.getOrDefault(v.player().getUniqueId(),v.player().getWorld().getName())));
        plain.add(Button.of(0,0,120,18).text("Previous world").onClick(c->cycleWorld(c,-1)));
        plain.add(Button.of(0,0,120,18).text("Next world").onClick(c->cycleWorld(c,1)));
        for(int row=0;row<PAGE_SIZE;row++) {
            final int index=row;
            plain.add(Button.of(0,0,180,18).text(v->rowText(v.player(),index)).enabled(v->rowId(v.player(),index)!=null)
                    .onClick(c->edit(c,rowId(c.player(),index))));
            plain.add(Button.of(0,0,180,18).text(v->rowText(v.player(),index)+" · "+rowToggleText(v.player(),index))
                    .enabled(v->rowId(v.player(),index)!=null).onClick(c->toggle(c,index)));
        }
        plain.add(Button.of(0,0,120,18).text("Add waypoint").onClick(this::create));
        plain.add(Button.of(0,0,120,18).text("Delete waypoints")
                .enabled(v->!service.personalIds(v.player()).isEmpty()).onClick(this::openDeleteSelection));
        plain.add(Button.of(0,0,120,18).text("Previous page").enabled(v->page(v.player())>0).onClick(c->page(c,-1)));
        plain.add(Button.of(0,0,120,18).text("Next page").enabled(v->page(v.player())<Math.max(0,(worldIds(v.player()).size()-1)/PAGE_SIZE)).onClick(c->page(c,1)));
        plain.add(Button.of(0,0,120,18).text("Waypoint settings").onClick(c->c.open(settingsScene())));
        b.plain(plain.toArray(de.flyingfinger.glyphwork.api.Element[]::new));
        b.plainColumns(1);
        return b.build();
    }

    private List<String> worldIds(Player p) {
        String w=selectedWorld.getOrDefault(p.getUniqueId(),p.getWorld().getName());
        return service.personalIds(p).stream().filter(id -> {
            var v=service.personalWaypoint(p,id); return v!=null && v.target().getWorld().getName().equals(w);
        }).toList();
    }
    private int page(Player p) {
        int max=Math.max(0,(worldIds(p).size()-1)/PAGE_SIZE);
        int value=Math.max(0,Math.min(max,pages.getOrDefault(p.getUniqueId(),0)));
        pages.put(p.getUniqueId(),value); return value;
    }
    private String rowId(Player p,int row) {
        List<String> ids=worldIds(p); int i=page(p)*PAGE_SIZE+row;
        return i<ids.size()?ids.get(i):null;
    }
    private Component rowName(Player p,int row) {
        String id=rowId(p,row); var w=id==null?null:service.personalWaypoint(p,id);
        return w==null?null:Component.text(w.displayName()+" · "+w.target().getBlockX()+", "+w.target().getBlockY()+", "+w.target().getBlockZ());
    }
    private String rowText(Player p,int row) {
        String id=rowId(p,row); var w=id==null?null:service.personalWaypoint(p,id);
        return w==null?"":(page(p)*PAGE_SIZE+row+1)+". "+w.displayName();
    }
    private TextColor rowColor(Player p,int row) {
        String id=rowId(p,row); var w=id==null?null:service.personalWaypoint(p,id);
        return TextColor.color(w==null?0x333333:w.style().textRgb());
    }
    private String rowToggleText(Player p,int row) {
        String id=rowId(p,row); var w=id==null?null:service.personalWaypoint(p,id);
        return w==null?"":(w.enabled()&&(!w.death()||service.deathMarkersVisible(p))?"ON":"OFF");
    }
    private TextColor rowToggleColor(Player p,int row) {
        return TextColor.color(switch(rowToggleText(p,row)) {
            case "ON" -> 0x278348;
            case "OFF" -> 0xA53D3D;
            default -> 0x555555;
        });
    }
    private String pageLabel(Player p) { return "Page "+(page(p)+1)+" / "+Math.max(1,(worldIds(p).size()+PAGE_SIZE-1)/PAGE_SIZE); }
    private void cycleWorld(Click c,int direction) {
        List<World> worlds=Bukkit.getWorlds(); int i=0;
        for (int n=0;n<worlds.size();n++) if(worlds.get(n).getName().equals(selectedWorld.get(c.player().getUniqueId()))) i=n;
        selectedWorld.put(c.player().getUniqueId(),worlds.get(Math.floorMod(i+direction,worlds.size())).getName());
        pages.put(c.player().getUniqueId(),0); c.reopen();
    }
    private void page(Click c,int delta) { pages.put(c.player().getUniqueId(),Math.max(0,page(c.player())+delta)); c.reopen(); }
    private void toggle(Click c,int row) {
        if(!authorized(c)||!service.allowFeature(c.player(),WaypointFeature.EDIT))return;
        String id=rowId(c.player(),row); if(id==null)return;
        var w=service.personalWaypoint(c.player(),id);
        if(w!=null) {
            if(w.death()&&!service.deathMarkersVisible(c.player())) {
                c.player().sendMessage(Component.text("Death markers are hidden. See Settings → Death history."));
                return;
            }
            service.setEnabled(c.player(),id,!w.enabled());
        }
        c.reopen();
    }
    private void edit(Click c,String id) {
        if(!authorized(c))return;
        if(id==null)return;
        if(!service.allowFeature(c.player(),WaypointFeature.EDIT))return;
        var w=service.personalWaypoint(c.player(),id); if(w==null)return;
        Draft d=new Draft(w.id(),w.displayName(),w.target(),w.mode(),w.style());
        d.enabled=w.enabled();
        drafts.put(c.player().getUniqueId(),d); c.open(editorScene());
    }
    private void create(Click c) {
        if(!authorized(c)||!service.allowFeature(c.player(),WaypointFeature.CREATE))return;
        Player p=c.player(); Draft d=new Draft(null,"",p.getLocation(),WaypointMode.PROJECTED,WaypointStyle.DEFAULT);
        String world=selectedWorld.getOrDefault(p.getUniqueId(),p.getWorld().getName());
        World target=Bukkit.getWorld(world);
        if(target!=null&&!world.equals(p.getWorld().getName())) {
            Location spawn=target.getSpawnLocation();
            d.world=world; d.x=spawn.getX(); d.y=spawn.getY(); d.z=spawn.getZ();
        }
        drafts.put(p.getUniqueId(),d); c.open(editorScene());
    }
    private Scene editorScene() {
        int top = 48;
        Scene.Builder b=Scene.builder("virtualwaypoints:editor",264,top+168).title(Component.text("Waypoint editor"))
                .onClose((c,reason)->{
                    clearSignInput(c.player());
                    if(reason==de.flyingfinger.glyphwork.api.CloseReason.PLAYER)saveOnClose(c);
                });
        b.add(Panel.of(0,top,264,168));
        b.add(Label.of(8,top+10,v->draftName(v.player()))
                .width(168).color(TextColor.color(0xFFFFFF)).shadow(true));
        b.add(Button.of(184,top+5,72,16).text("Rename")
                .tooltip("Type a new name on a sign").onClick(this::rename));
        b.add(Label.of(8,top+30,v->draftWorld(v.player()))
                .width(64).color(TextColor.color(0xFFFFFF)));
        b.add(Button.of(72,top+25,20,16).text("‹").tooltip("Previous world").onClick(c->cycleDraftWorld(c,-1)));
        b.add(Button.of(96,top+25,20,16).text("›").tooltip("Next world").onClick(c->cycleDraftWorld(c,1)));
        b.add(Button.of(120,top+25,40,16).text("Here").tooltip("Use your current position").onClick(this::usePlayerPosition));
        b.add(Button.of(168,top+25,88,16).text(v->"Mode: "+modeName(v.player()))
                .tooltip("Switch marker mode").onClick(this::toggleDraftMode));
        b.add(Label.of(8,top+50,v->coordinateLine(v.player(),"X",0)).width(80));
        b.add(Label.of(92,top+50,v->coordinateLine(v.player(),"Y",1)).width(80));
        b.add(Label.of(176,top+50,v->coordinateLine(v.player(),"Z",2)).width(80));
        b.add(Button.of(144,top+63,112,16).text("Custom coords…")
                .tooltip("Enter X, Y and Z on a sign").onClick(this::openCoordinateSign));
        b.add(Label.of(8,top+89,"R:").width(24).color(TextColor.color(0xFFFFFF)));
        b.add(Slider.of(32,top+85,224,0,255,1).value(v->channelDraft(v.player(),0))
                .tint(v->draftTint(v.player())).onChange((c,value)->setDraftChannel(c,0,(int)value)));
        b.add(Label.of(8,top+107,"G:").width(24).color(TextColor.color(0xFFFFFF)));
        b.add(Slider.of(32,top+103,224,0,255,1).value(v->channelDraft(v.player(),1))
                .tint(v->draftTint(v.player())).onChange((c,value)->setDraftChannel(c,1,(int)value)));
        b.add(Label.of(8,top+125,"B:").width(24).color(TextColor.color(0xFFFFFF)));
        b.add(Slider.of(32,top+121,224,0,255,1).value(v->channelDraft(v.player(),2))
                .tint(v->draftTint(v.player())).onChange((c,value)->setDraftChannel(c,2,(int)value)));
        b.add(Button.of(8,top+144,56,16).text("Close").onClick(this::closeEditor));
        b.add(Button.of(96,top+144,56,16).text("Cancel").onClick(c->{drafts.remove(c.player().getUniqueId());c.back();}));
        b.add(Button.of(160,top+144,96,16).text("Apply & Save").tint(TextColor.color(0x39864B)).onClick(this::save));
        b.plain(Label.of(0,0,"Waypoint editor"),
                Button.of(0,0,120,18).text(v->draftName(v.player())).onClick(this::rename),
                Button.of(0,0,120,18).text(v->draftWorld(v.player())).onClick(c->cycleDraftWorld(c,1)),
                Button.of(0,0,120,18).text("Use my position").onClick(this::usePlayerPosition),
                Label.of(0,0,v->coordinateLine(v.player(),"X",0)+"  "+coordinateLine(v.player(),"Y",1)
                        +"  "+coordinateLine(v.player(),"Z",2)),
                Button.of(0,0,120,18).text("Custom coordinates").onClick(this::openCoordinateSign),
                Button.of(0,0,120,18).text(v->"Red: "+channelDraft(v.player(),0)).onClick(c->adjustDraftChannel(c,0,1)),
                Button.of(0,0,120,18).text(v->"Green: "+channelDraft(v.player(),1)).onClick(c->adjustDraftChannel(c,1,1)),
                Button.of(0,0,120,18).text(v->"Blue: "+channelDraft(v.player(),2)).onClick(c->adjustDraftChannel(c,2,1)),
                Button.of(0,0,120,18).text(v->"Marker mode: "+modeName(v.player())).onClick(this::toggleDraftMode),
                Button.of(0,0,120,18).text("Cancel").onClick(c->{drafts.remove(c.player().getUniqueId());c.back();}),
                Button.of(0,0,120,18).text("Save waypoint").onClick(this::save));
        return b.build();
    }
    private String coordinateLine(Player player,String axis,int index) {
        return axis+": "+formatCoordinate(draftCoordinate(player,index));
    }
    private String draftName(Player p) {
        Draft d=drafts.get(p.getUniqueId()); return d==null?"Waypoint name":(d.name.isBlank()?"Set waypoint name":d.name);
    }
    private String draftWorld(Player p) { Draft d=drafts.get(p.getUniqueId()); return d==null?"World":d.world; }
    private double draftCoordinate(Player p,int axis) {
        Draft d=drafts.get(p.getUniqueId()); return d==null?0:axis==0?d.x:axis==1?d.y:d.z;
    }
    private String formatCoordinate(double value) { return String.format(Locale.ROOT,"%.2f",value); }
    private int channelDraft(Player p,int channel) {
        Draft d=drafts.get(p.getUniqueId()); return d==null?0:channel==0?d.r:channel==1?d.g:d.b;
    }
    private TextColor draftTint(Player p) {
        Draft d=drafts.get(p.getUniqueId()); return TextColor.color(d==null?0:d.rgb());
    }
    private String modeName(Player p) {
        Draft d=drafts.get(p.getUniqueId()); return d!=null&&d.mode==WaypointMode.WORLD?"World":"Projected";
    }
    private void rename(Click click) {
        Draft draft = drafts.get(click.player().getUniqueId());
        if (draft == null) return;
        openSignInput(click, draft, List.of(Component.empty(), Component.empty(), Component.empty(),
                Component.text("Waypoint name")), lines -> {
            List<String> nameLines = lines.subList(0, 3).stream()
                    .map(this::signText).filter(line -> !line.isEmpty()).toList();
            if (!nameLines.isEmpty()) draft.name = String.join(" ", nameLines);
        });
    }
    private void cycleDraftWorld(Click c,int direction) {
        Draft d=drafts.get(c.player().getUniqueId()); if(d==null)return;
        List<World> worlds=Bukkit.getWorlds(); int i=0;
        for(int n=0;n<worlds.size();n++)if(worlds.get(n).getName().equals(d.world))i=n;
        World next=worlds.get(Math.floorMod(i+direction,worlds.size()));
        d.world=next.getName(); Location spawn=next.getSpawnLocation();
        d.x=spawn.getX();d.y=spawn.getY();d.z=spawn.getZ();
        c.reopen();
    }
    private void usePlayerPosition(Click c) {
        Draft d=drafts.get(c.player().getUniqueId()); if(d==null)return;
        Location loc=c.player().getLocation(); d.world=loc.getWorld().getName();
        d.x=loc.getX();d.y=loc.getY();d.z=loc.getZ();
        c.reopen();
    }
    private void openCoordinateSign(Click click) {
        Player player = click.player();
        Draft draft = drafts.get(player.getUniqueId());
        if (draft == null) return;
        List<Component> lines = List.of(
                Component.text(coordinateLine(player,"X",0)),
                Component.text(coordinateLine(player,"Y",1)),
                Component.text(coordinateLine(player,"Z",2)),
                Component.empty());
        openSignInput(click, draft, lines, submitted -> {
            double x = signCoordinate(submitted.get(0), "X", draft.x);
            double y = signCoordinate(submitted.get(1), "Y", draft.y);
            double z = signCoordinate(submitted.get(2), "Z", draft.z);
            validateCoordinates(draft.world, x, y, z);
            draft.x = x;
            draft.y = y;
            draft.z = z;
        });
    }

    private void openSignInput(Click click, Draft draft, List<Component> lines, Consumer<List<Component>> submit) {
        if (!authorized(click)) return;
        Player player = click.player();
        if (signInputs.containsKey(player.getUniqueId())) return;

        Location position = player.getLocation().toBlockLocation();
        World world = player.getWorld();
        position.setY(Math.clamp(position.getBlockY() + 2, world.getMinHeight(), world.getMaxHeight() - 1));

        signInputs.put(player.getUniqueId(), new SignInput(position, draft, click, submit));
        DialogFactory.close(player);
        player.sendBlockChange(position, Material.OAK_SIGN.createBlockData());
        player.sendSignChange(position, lines);
        player.openVirtualSign(Position.block(position), Side.FRONT);
    }

    @EventHandler
    public void onSignInputChange(UncheckedSignChangeEvent event) {
        Player player = event.getPlayer();
        SignInput sign = signInputs.get(player.getUniqueId());
        if (sign == null || event.getSide() != Side.FRONT || !player.getWorld().equals(sign.location().getWorld())
                || !Position.block(sign.location()).equals(event.getEditedBlockPosition())) return;

        event.setCancelled(true);
        clearSignInput(player);
        if (drafts.get(player.getUniqueId()) != sign.draft() || !authorized(sign.editor())) return;
        try {
            sign.submit().accept(event.lines());
        } catch (IllegalArgumentException ex) {
            player.sendMessage(Component.text(ex.getMessage()));
        }
        sign.editor().reopen();
    }

    private double signCoordinate(Component line, String axis, double original) {
        String text = signText(line);
        if (text.regionMatches(true, 0, axis + ":", 0, 2)) text = text.substring(2).strip();
        if (text.equals(formatCoordinate(original))) return original;
        return WaypointDialogs.coordinate(text.replace(',', '.'));
    }

    private String signText(Component line) {
        return PlainTextComponentSerializer.plainText().serialize(line).strip();
    }

    private void clearSignInput(Player player) {
        SignInput sign = signInputs.remove(player.getUniqueId());
        if (sign == null || !player.getWorld().equals(sign.location().getWorld())) return;
        Location location = sign.location();
        if (!player.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return;
        var block = location.getBlock();
        player.sendBlockChange(location, block.getBlockData());
        if (block.getState() instanceof TileState tile) player.sendBlockUpdate(location, tile);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        signInputs.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        signInputs.remove(event.getPlayer().getUniqueId());
    }
    private void setDraftChannel(Click c,int channel,int value) {
        Draft d=drafts.get(c.player().getUniqueId()); if(d==null)return;
        if(channel==0)d.r=Math.max(0,Math.min(255,value));
        else if(channel==1)d.g=Math.max(0,Math.min(255,value));
        else d.b=Math.max(0,Math.min(255,value));
        c.reopen();
    }
    private void adjustDraftChannel(Click c,int channel,int delta) {
        setDraftChannel(c,channel,channelDraft(c.player(),channel)+delta);
    }
    private void toggleDraftMode(Click c) {
        Draft d=drafts.get(c.player().getUniqueId()); if(d==null)return;
        d.mode=d.mode==WaypointMode.PROJECTED?WaypointMode.WORLD:WaypointMode.PROJECTED;c.reopen();
    }
    private void save(Click c) {
        if(!authorized(c))return;
        Player p=c.player(); Draft d=drafts.get(p.getUniqueId()); if(d==null)return;
        try {
            persistDraft(p,d);
            drafts.remove(p.getUniqueId()); Glyphwork.get().open(p,listScene());
        } catch(IllegalArgumentException ex) { p.sendMessage(Component.text(ex.getMessage())); c.reopen(); }
    }
    private void closeEditor(Click c) {
        if(!authorized(c))return;
        Player p=c.player(); Draft d=drafts.get(p.getUniqueId()); if(d==null){c.close();return;}
        try {
            persistDraft(p,d);
            drafts.remove(p.getUniqueId());
            c.close();
        } catch(IllegalArgumentException ex) {
            p.sendMessage(Component.text(ex.getMessage()));
            c.reopen();
        }
    }
    private void saveOnClose(Click c) {
        Player p=c.player(); Draft d=drafts.get(p.getUniqueId());
        if(d==null||!authorized(c))return;
        try {
            persistDraft(p,d);
            drafts.remove(p.getUniqueId());
            p.sendMessage(Component.text("Waypoint saved."));
        } catch(IllegalArgumentException ex) {
            p.sendMessage(Component.text(ex.getMessage()));
        }
    }
    private void persistDraft(Player p,Draft d) {
        World world=validateCoordinates(d.world,d.x,d.y,d.z);
        if(d.id!=null&&service.personalWaypoint(p,d.id)==null)
            throw new IllegalArgumentException("That waypoint no longer exists.");
        String name=d.name.isBlank()?"Waypoint "+(int)Math.floor(d.x)+", "+(int)Math.floor(d.y)+", "+(int)Math.floor(d.z):d.name;
        String id=d.id==null?newId(p,name):d.id;
        service.createPersonal(p,id,name,new Location(world,d.x,d.y,d.z),d.mode,new WaypointStyle(d.rgb(),d.background));
        if(!d.enabled)service.setEnabled(p,id,false);
    }
    private World validateCoordinates(String worldName,double x,double y,double z) {
        World world=Bukkit.getWorld(worldName);
        if(world==null)throw new IllegalArgumentException("World is not available.");
        if(Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||y<world.getMinHeight()||y>=world.getMaxHeight())
            throw new IllegalArgumentException("Coordinates are outside this world's bounds.");
        return world;
    }
    private String newId(Player p,String name) {
        String base=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+","-").replaceAll("^-+|-+$","");
        if(base.isBlank())base="waypoint"; if(base.length()>48)base=base.substring(0,48);
        String id=base; int suffix=2;
        while(service.contains(p,id)) { String tail="-"+suffix++; id=base.substring(0,Math.min(base.length(),64-tail.length()))+tail; }
        return id;
    }
    private boolean authorized(Click click) {
        if(click.player().hasPermission("virtualwaypoints.use"))return true;
        click.player().sendMessage(Component.text("You no longer have permission to manage waypoints."));
        return false;
    }
    private Scene settingsScene() {
        Scene.Builder b=Scene.builder("virtualwaypoints:settings",224,120).title(Component.text("Waypoint settings"))
                .background();
        b.add(Label.of(8,8,"Projection distance").color(TextColor.color(0xFFFFFF)));
        b.add(Button.of(128,4,88,18).text(v->(int)service.projectionDistance(v.player())+" blocks")
                .tooltip("Limited by view distance. The target stays at its real coordinates.")
                .onClick(this::cycleProjectionDistance));
        b.add(Label.of(8,35,"Update interval").color(TextColor.color(0xFFFFFF)));
        b.add(Button.of(128,31,88,18).text(v->service.updateTicks()+" ticks").onClick(c->{
            if(!canChangeSettings(c))return;
            service.updateTicks(service.updateTicks()>=20?1:service.updateTicks()+1);c.reopen();}));
        b.add(Label.of(8,62,"Teleport duration").color(TextColor.color(0xFFFFFF)));
        b.add(Button.of(128,58,88,18).text(v->service.teleportDuration()+" tick(s)").onClick(c->{
            if(!canChangeSettings(c))return;
            service.teleportDuration(service.teleportDuration()==0?1:0);c.reopen();}));
        b.add(Button.of(8,91,64,18).text("Back").onClick(c->c.back()));
        b.add(Button.of(112,91,104,18).text("Death history").onClick(c->c.open(deathHistoryScene())));
        b.plain(Label.of(0,0,"Settings: projection range, update interval, teleport duration."),
                Button.of(0,0,120,18).text(v->"Projection distance: "+(int)service.projectionDistance(v.player()))
                        .onClick(this::cycleProjectionDistance),
                Button.of(0,0,120,18).text(v->"Update interval: "+service.updateTicks()).onClick(c->{
                     if(!canChangeSettings(c))return;
                    service.updateTicks(service.updateTicks()>=20?1:service.updateTicks()+1);c.reopen();}),
                Button.of(0,0,120,18).text(v->"Teleport duration: "+service.teleportDuration()).onClick(c->{
                     if(!canChangeSettings(c))return;
                    service.teleportDuration(service.teleportDuration()==0?1:0);c.reopen();}),
                Button.of(0,0,120,18).text("Death history").onClick(c->c.open(deathHistoryScene())),
                Button.of(0,0,120,18).text("Back").onClick(c->c.back()));
        return b.build();
    }

    private void cycleProjectionDistance(Click click) {
        if (!canChangeSettings(click)) return;
        service.cycleProjectionDistance(click.player());
        click.reopen();
    }

    private boolean canChangeSettings(Click click) {
        return authorized(click) && service.allowFeature(click.player(), WaypointFeature.SETTINGS);
    }

    private Scene deathHistoryScene() {
        Scene.Builder scene = Scene.builder("virtualwaypoints:death-history", 264, 120)
                .title(Component.text("Death history")).background();
        Button toggle = Button.of(8, 8, 144, 16).text(view -> {
            Player player = view.player();
            if (service.isFeatureBlocked(player, WaypointFeature.DEATH_MARKERS)) return "Death markers: Locked";
            return "Death markers: " + (service.deathMarkersVisible(player) ? "ON" : "OFF");
        }).onClick(click -> {
            if (!authorized(click)) return;
            service.toggleDeathMarkers(click.player());
            click.reopen();
        });
        scene.add(toggle);
        List<de.flyingfinger.glyphwork.api.Element> plain = new ArrayList<>();
        plain.add(toggle);
        for (int i = 0; i < 3; i++) {
            int index = i;
            Label row = Label.of(8, 34 + i * 18, view -> deathHistoryLine(view.player(), index))
                    .width(248).color(TextColor.color(0xFFFFFF));
            scene.add(row);
            plain.add(row);
        }
        Button back = Button.of(8, 96, 56, 16).text("Back").onClick(Click::back);
        scene.add(back);
        plain.add(back);
        scene.plain(plain);
        return scene.build();
    }

    private String deathHistoryLine(Player player, int index) {
        List<WaypointTarget> history = service.deathHistory(player);
        if (history.isEmpty() && index == 0) return "No deaths recorded.";
        if (index >= history.size()) return "";
        WaypointTarget target = history.get(index);
        return (index + 1) + ". " + target.world() + " · " + formatCoordinate(target.x())
                + ", " + formatCoordinate(target.y()) + ", " + formatCoordinate(target.z());
    }
    private void openDeleteSelection(Click click) {
        if (!canDelete(click)) return;
        click.page("delete-selection", 0);
        click.open(deleteSelectionScene(new LinkedHashSet<>()));
    }

    private boolean canDelete(Click click) {
        return authorized(click) && service.allowFeature(click.player(), WaypointFeature.DELETE);
    }

    private Scene deleteSelectionScene(Set<WaypointService.DeletionCandidate> selected) {
        int top = 32;
        Label count = Label.of(8, top + 9, v -> "Selected: " + selected.size())
                .width(248).color(TextColor.color(0xFFFFFF));
        ListView<WaypointService.DeletionCandidate> rows = ListView.of(
                "delete-selection", 8, top + 24, 248, PAGE_SIZE,
                v -> service.deletionCandidates(v.player()));
        rows.text(entry -> (selected.contains(entry) ? "[x] " : "[ ] ")
                        + entry.name() + " · " + entry.target().world())
                .tooltip(entry -> Component.text(entry.name() + " · " + entry.target().world() + " · "
                        + formatCoordinate(entry.target().x()) + ", " + formatCoordinate(entry.target().y())
                        + ", " + formatCoordinate(entry.target().z())))
                .selectedIf((v, entry) -> selected.contains(entry))
                .selectedTint(TextColor.color(0xA94444))
                .onClick((click, entry) -> {
                    if (!canDelete(click)) return;
                    if (!selected.remove(entry)) selected.add(entry);
                    click.reopen();
                });
        Button cancel = Button.of(8, top + 152, 64, 16).text("Cancel").onClick(Click::back);
        Button delete = Button.of(128, top + 152, 128, 16).text(v -> "Delete selected (" + selected.size() + ")")
                .tint(TextColor.color(0xA94444)).enabled(v -> !selected.isEmpty())
                .onClick(click -> {
                    if (canDelete(click) && !selected.isEmpty()) click.open(confirmDeleteScene(List.copyOf(selected)));
                });
        return Scene.builder("virtualwaypoints:delete-selection", 264, top + 176)
                .title(Component.text("Select waypoints to delete"))
                .add(Panel.of(0, top, 264, 176), count, rows, cancel, delete)
                .plain(count, rows, cancel, delete).build();
    }

    private Scene confirmDeleteScene(List<WaypointService.DeletionCandidate> selected) {
        int top = 32;
        Label message = Label.of(8, top + 14, "Delete " + selected.size() + " selected waypoint(s)?")
                .width(248).color(TextColor.color(0xFFFFFF));
        Button back = Button.of(8, top + 40, 64, 16).text("Back").onClick(Click::back);
        Button confirm = Button.of(128, top + 40, 128, 16).text("Confirm delete")
                .tint(TextColor.color(0xA94444)).onClick(click -> {
                    if (!canDelete(click)) return;
                    Player player = click.player();
                    try {
                        int removed = service.removeSelected(player, selected);
                        player.sendMessage(Component.text("Deleted " + removed + " waypoint(s)."));
                        Glyphwork.get().open(player, listScene());
                    } catch (IOException ex) {
                        player.sendMessage(Component.text("Could not save the deletion. Try again."));
                    }
                });
        return Scene.builder("virtualwaypoints:confirm-delete", 264, top + 64)
                .title(Component.text("Confirm removal"))
                .add(Panel.of(0, top, 264, 64), message, back, confirm)
                .plain(message, back, confirm).build();
    }
}
