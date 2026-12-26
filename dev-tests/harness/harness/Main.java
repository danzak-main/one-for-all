package harness;
import settingshub.adapter.*; import settingshub.core.*; import java.util.*;
public final class Main {
  static int failures = 0;
  static void check(boolean ok, String what){ System.out.println((ok ? "  ok   " : "  FAIL ") + what); if (!ok) failures++; }
  static Setting find(ModEntry e, String name){ for (Setting s : e.settings) if (s.name.equals(name)) return s; throw new AssertionError("no setting " + name + " in " + names(e)); }
  static List<String> names(ModEntry e){ List<String> l = new ArrayList<>(); for (Setting s : e.settings) l.add(s.kind + ":" + s.name + "@" + s.path); return l; }
  public static void main(String[] a) throws Exception {
    // ResourcefulConfig
    System.out.println("ResourcefulConfig (Feesh-like):");
    fakerc.Impl.setup();
    ModEntry rc = new ModEntry("feesh", "Feesh");
    new ResourcefulConfigAdapter().load(null, rc, null);
    System.out.println("  read: " + names(rc));
    Setting en = find(rc, "Enabled"); check(en.kind == Setting.Kind.TOGGLE && en.getBoolean(), "toggle reads true");
    en.toggle(); check(!en.getBoolean() && en.error == null, "toggle writes false");
    check(en.path.equals("General"), "separator becomes the path: " + en.path);
    Setting size = find(rc, "Hook timer size"); check(size.kind == Setting.Kind.SLIDER && size.min == 0 && size.max == 10, "range becomes a 0-10 slider");
    size.setNumber(7.4); check(size.getNumber() == 7, "slider rounds to int and writes: " + size.getNumber());
    Setting nm = find(rc, "Party name"); check(nm.setText("xyz") && nm.getText().equals("xyz"), "text writes");
    Setting mode = find(rc, "Mode"); check(mode.display().equals("Slow"), "enum label: " + mode.display());
    mode.cycle(1); check(mode.display().equals("Fast"), "enum cycles forward: " + mode.display()); mode.cycle(-2); check(mode.display().equals("Very fast"), "enum wraps backward: " + mode.display());
    Setting ratio = find(rc, "Ratio"); check(ratio.kind == Setting.Kind.TEXT && ratio.path.equals("FISHING"), "category path + unranged double is text: " + ratio.path);
    check(ratio.setText("0.75") && ratio.getText().equals("0.75"), "double text writes"); check(!ratio.setText("abc"), "bad number refused");
    rc.save(); check(fakerc.Impl.saves() == 1, "save calls the config's save once");
    rc.save(); check(fakerc.Impl.saves() == 1, "no second save when nothing changed");

    // MoulConfig / SkyHanni
    System.out.println("MoulConfig (SkyHanni-like, relocated package):");
    ModEntry sh = new ModEntry("skyhanni", "SkyHanni");
    new MoulConfigAdapter().load(null, sh, null);
    System.out.println("  read: " + names(sh));
    check(sh.settings.stream().noneMatch(s -> s.name.equals("Waypoint Stuff")), "accordion itself is not a row");
    Setting wp = find(sh, "Show Waypoints"); check(wp.kind == Setting.Kind.TOGGLE && wp.path.equals("Mining > Waypoint Stuff"), "boolean in accordion: " + wp.path);
    wp.toggle(); check(wp.getBoolean() && at.hannibal2.skyhanni.SkyHanniMod.FEATURES.waypoints.get(), "Property toggle writes through");
    check(wp.primary && wp.category.equals(List.of("Mining")) && wp.group.equals(List.of("Waypoint Stuff")), "FeatureToggle, category and accordion reach the featurizer: " + wp.category + wp.group);
    check(!find(sh, "Range").primary, "unmarked option is not primary");
    Setting rg = find(sh, "Range"); check(rg.kind == Setting.Kind.SLIDER && rg.max == 50, "slider from annotation"); rg.setNumber(33); check(at.hannibal2.skyhanni.SkyHanniMod.FEATURES.range == 33, "int slider writes an int");
    Setting pos = find(sh, "Position"); check(pos.display().equals("Top Left"), "enum dropdown uses toString: " + pos.display()); pos.cycle(1); check(pos.display().equals("Center"), "enum dropdown cycles");
    Setting lv = find(sh, "Level"); check(lv.display().equals("Off"), "index dropdown label"); lv.cycle(-1); check(lv.display().equals("High") && at.hannibal2.skyhanni.SkyHanniMod.FEATURES.level == 2, "index dropdown wraps");
    Setting btn = find(sh, "Edit GUI"); check(btn.kind == Setting.Kind.ACTION && btn.actionLabel.equals("Edit"), "button"); btn.runAction(); check(at.hannibal2.skyhanni.SkyHanniMod.FEATURES.ran == 7, "button runs runnable 7");
    sh.save(); check(at.hannibal2.skyhanni.SkyHanniMod.FEATURES.saves == 1, "saveNow called");

    // SBO
    System.out.println("SBO config:");
    ModEntry sbo = new ModEntry("sbo", "SkyblockOverhaul");
    new SboAdapter().load(null, sbo, null);
    System.out.println("  read: " + names(sbo));
    Setting bur = find(sbo, "Burrow waypoints"); check(bur.getBoolean() && bur.path.equals("Diana > Burrows"), "bool + section path: " + bur.path); bur.toggle(); check(!bur.getBoolean(), "bool writes via set()");
    Setting vol = find(sbo, "Volume"); check(vol.kind == Setting.Kind.SLIDER && vol.max == 100, "range slider"); vol.setNumber(80); check(vol.getNumber() == 80, "setNumber writes");
    Setting st = find(sbo, "Style"); st.cycle(1); check(st.display().equals("Modern"), "option entry cycles: " + st.display());
    Setting ch = find(sbo, "Choice"); check(ch.display().equals("Alpha"), "choice label"); ch.cycle(1); check(ch.display().equals("Beta"), "choice cycles");
    Setting tr = find(sbo, "Tracker on"); check(tr.path.equals("Diana > Burrows > Tracker"), "nested category path: " + tr.path);
    check(find(sbo, "Burrow lines").parent == bur, "needs-it-on requirement makes it an option of the setting above");
    check(find(sbo, "Hide in hub").parent == null, "needs-it-off requirement doesn't");
    Setting rare = find(sbo, "Rare Mobs"); check(rare.kind == Setting.Kind.TOGGLE && rare.getBoolean(), "titled sub becomes an on/off switch");
    rare.toggle(); check(!net.sbo.mod.settings.Settings.rareMobs.getEnabled(), "sub switch writes setEnabled"); rare.toggle();
    Setting av = find(sbo, "Alert volume"); check(av.parent == find(sbo, "Inquisitor alert") && av.category.contains("Rare Mobs"), "requirement inside a sub, sub in category: " + av.category);
    check(find(sbo, "Announce in party").group.equals(List.of("Announce")) && find(sbo, "Channel").group.equals(List.of("Announce")), "settings under a panel share its group");
    sbo.save(); check(net.sbo.mod.settings.Settings.INSTANCE.saves == 1 && net.sbo.mod.settings.Settings.INSTANCE.lastAutosave, "save(true) called");

    // Butcher
    System.out.println("Butcher:");
    ModEntry bu = new ModEntry("butcher", "Butcher");
    new ButcherAdapter().load(null, bu, null);
    System.out.println("  read: " + names(bu));
    var cfg = com.butcher.ButcherClient.config;
    Setting dur = find(bu, "Guillotine length (ms)"); check(dur.kind == Setting.Kind.SLIDER && dur.min == 800 && dur.max == 5000, "known int becomes a slider with Butcher's range");
    dur.setNumber(3000); check(cfg.animationDurationMs == 3000, "slider writes the int field"); dur.setNumber(99999); check(cfg.animationDurationMs == 5000, "clamped to Butcher's max");
    Setting am = find(bu, "Cutscene style"); am.cycle(1); check(cfg.animationMode == com.butcher.ButcherClient.AnimationMode.NONE, "enum field wraps to NONE");
    Setting sc = bu.settings.stream().filter(x -> x.group.equals(List.of("Scatha Cutscene")) && x.name.equals("Enabled")).findFirst().orElseThrow();
    check(!sc.getBoolean(), "Scatha switch reads off when style is NONE"); sc.toggle(); check(cfg.animationMode == com.butcher.ButcherClient.AnimationMode.SCOPE, "switching on brings back the last style");
    sc.toggle(); check(cfg.animationMode == com.butcher.ButcherClient.AnimationMode.NONE && cfg.lastStyle == com.butcher.ButcherClient.AnimationMode.SCOPE, "switching off parks the style"); sc.toggle();
    List<Setting> vg = bu.settings.stream().filter(x -> x.group.equals(List.of("Vanguard Corpse Cutscene"))).toList();
    check(vg.size() == 4 && vg.get(0).name.equals("Enabled") && vg.get(0).primary && vg.get(1).name.equals("Hide chat"), "prefix group, master first and named Enabled: " + vg.stream().map(x -> x.name).toList());
    check(find(bu, "Speed").kind == Setting.Kind.SLIDER && find(bu, "Speed").min == 50, "speed uses Butcher's 50-200 range");
    check(find(bu, "Busts").display().equals("Whole cutscene"), "busts index shown as its choice");
    check(bu.settings.stream().noneMatch(x -> x.name.equals("Welcomed") || x.name.equals("Last style")), "bookkeeping fields skipped");
    check(bu.settings.stream().noneMatch(s -> s.name.equals("List") || s.name.equals("Min")), "lists and static fields skipped");
    bu.save(); check(com.butcher.ButcherClient.config.saves == 1, "save called");


    // Odin
    System.out.println("Odin:");
    ModEntry od = new ModEntry("odin", "Odin");
    new OdinAdapter().load(null, od, null);
    System.out.println("  read: " + names(od));
    var mm = com.odtheking.odin.features.ModuleManager.INSTANCE;
    Setting croesusOn = od.settings.get(0);
    check(croesusOn.name.equals("Enabled") && croesusOn.primary && croesusOn.group.equals(List.of("Croesus")) && croesusOn.category.equals(List.of("Dungeon")), "module switch is the feature's main toggle");
    croesusOn.toggle(); check(com.odtheking.odin.features.ModuleManager.CROESUS.getEnabled() && com.odtheking.odin.features.ModuleManager.CROESUS.enables == 1, "module switch goes through toggle()");
    croesusOn.toggle(); check(com.odtheking.odin.features.ModuleManager.CROESUS.disables == 1, "and off again runs onDisable");
    Setting scale = find(od, "Scale"); check(scale.kind == Setting.Kind.SLIDER && scale.min == 1 && scale.max == 5 && scale.integer, "number setting range read from its private fields");
    check(scale.group.equals(List.of("Croesus", "Colors")), "settings after a dropdown are in its section: " + scale.group);
    scale.setNumber(3.6); check(com.odtheking.odin.features.ModuleManager.SCALE.getValue() == 4, "number writes through Odin's setter");
    Setting mode2 = find(od, "Mode"); check(mode2.display().equals("Leap Menu"), "selector label like Odin's: " + mode2.display()); mode2.cycle(1); check(mode2.display().equals("Click"), "selector cycles");
    check(od.settings.stream().noneMatch(x -> x.name.equals("Secret") || x.name.equals("Colors")), "hidden settings and dropdown headers skipped");
    check(od.settings.stream().noneMatch(x -> x.path.contains("Dev Thing")), "dev modules skipped");
    check(find(od, "Keybind").kind == Setting.Kind.LINK, "keybinds link to Odin's menu");
    od.save(); check(mm.saves == 1, "save goes to saveConfigurations: " + mm.saves);

    // Features
    System.out.println("Features:");
    ModEntry sb = new ModEntry("skyblocker", "Skyblocker");
    YaclAdapter.readConfig(sb, fakeyacl.Fake.build());
    Library lib = Library.build(List.of(rc, sh, sbo, bu, od, sb));
    for (Feature f : lib.features) System.out.println("  " + f.place.topic().name + " / " + f.place.sub().name + " : " + f.title + "  " + f.impls.stream().map(i -> i.mod.id + (i.toggle != null ? "[t]" : "") + "+" + i.options.size()).toList());
    Feature croesus = lib.features.stream().filter(f -> f.title.equals("Croesus Helper")).findFirst().orElse(null);
    check(croesus != null && croesus.merged() && croesus.impls.size() == 2, "Odin's Croesus and Skyblocker's Croesus Helper merge into one button");
    if (croesus != null) {
      check(croesus.place.topic() == Topics.DUNGEONS, "merged feature sorted into Dungeons: " + croesus.place.topic().name);
      Impl odinImpl = croesus.impls.stream().filter(i -> i.mod == od).findFirst().orElseThrow();
      check(odinImpl.options.stream().anyMatch(x -> x.name.equals("Scale")) && "Colors".equals(odinImpl.sections.get(find(od, "Scale"))), "Odin options carry their dropdown section");
      croesus.use(odinImpl);
      check(com.odtheking.odin.features.ModuleManager.CROESUS.getEnabled() && !find(sb, "Croesus Helper").getBoolean(), "choosing Odin turns Odin on and Skyblocker's off");
    }
    Feature leap = lib.features.stream().filter(f -> f.title.equals("Leap Menu")).findFirst().orElse(null);
    check(leap != null && leap.impls.size() == 1 && leap.hasToggle() && leap.isOn(), "a lone module is one switch with its options");
    Feature van = lib.features.stream().filter(f -> f.title.equals("Vanguard Corpse Cutscene")).findFirst().orElse(null);
    check(van != null && van.main().options.size() == 3 && van.place.topic() == Topics.MINING, "Butcher group is one feature in Mining: " + (van == null ? "-" : van.place.topic().name));
    Feature burrow = lib.features.stream().filter(f -> f.title.equals("Burrow waypoints")).findFirst().orElse(null);
    check(burrow != null && burrow.main().options.stream().anyMatch(x -> x.name.equals("Burrow lines")), "SBO option nests under the setting it needs");
    check(burrow != null && burrow.place.topic() == Topics.DIANA, "SBO burrows sorted into Diana");
    check(lib.features.stream().noneMatch(f -> f.title.equals("Burrow lines")), "and is not its own button too");
    Feature wpF = lib.features.stream().filter(f -> f.impls.get(0).mod == sh && f.hasToggle()).findFirst().orElse(null);
    check(wpF != null && wpF.title.equals("Waypoint Stuff") && wpF.main().options.size() == 1, "SkyHanni accordion with a feature toggle is one feature: " + wpF);

    // ---- 0.4.0 ----
    System.out.println("Conflicts:");
    if (croesus != null) {
      Impl odinImpl = croesus.impls.stream().filter(i -> i.mod == od).findFirst().orElseThrow();
      Impl sbImpl = croesus.impls.stream().filter(i -> i.mod == sb).findFirst().orElseThrow();
      croesus.use(odinImpl);
      check(!croesus.conflicting() && !lib.conflicts(null).contains(croesus), "one mod on is not a conflict");
      find(sb, "Croesus Helper").setBoolean(true);
      check(croesus.conflicting() && lib.conflicts(null).contains(croesus), "both mods on is a conflict");
      check(lib.conflicts(od).contains(croesus) && lib.conflicts(sh).isEmpty(), "conflicts filter by mod tab");
      croesus.use(sbImpl);
      check(!croesus.conflicting() && find(sb, "Croesus Helper").getBoolean() && !com.odtheking.odin.features.ModuleManager.CROESUS.getEnabled(), "picking one clears it");

      System.out.println("Undo:");
      History.clear();
      croesus.use(odinImpl);
      check(History.size() == 2, "choosing a mod records both switches: " + History.size());
      History.undoLast(lib.mods);
      check(History.size() == 0 && find(sb, "Croesus Helper").getBoolean() && !com.odtheking.odin.features.ModuleManager.CROESUS.getEnabled(), "one Ctrl+Z undoes the whole choice");
    }
    History.clear();
    Setting slid = find(od, "Scale");
    double before = slid.getNumber();
    slid.setNumber(2); slid.setNumber(3);
    check(History.size() == 1, "dragging a slider is one change, not many: " + History.size());
    History.undoLast(lib.mods);
    check(slid.getNumber() == before && History.size() == 0, "undo puts the slider back: " + slid.getNumber());
    slid.setNumber(2); slid.setNumber(before);
    check(History.size() == 0, "changing and changing back leaves nothing to undo");
    Setting md = find(od, "Mode");
    String was = md.display();
    md.cycle(1); md.cycle(1);
    History.undoLast(lib.mods);
    check(md.display().equals(was), "undo steps a choice back: " + md.display() + " vs " + was);
    Setting t1 = find(od, "Scale"); t1.setNumber(5);
    md.cycle(1);
    History.Change first = History.all().get(0);
    History.undo(first, lib.mods);
    check(t1.getNumber() == before && !md.display().equals(was) && History.size() == 1, "undo one row leaves the others");
    History.undoAll(lib.mods);
    check(md.display().equals(was) && History.size() == 0, "undo all");
    check(History.all().isEmpty() && !History.undoLast(lib.mods), "nothing to undo is fine");

    System.out.println("Favourites and moving:");
    java.nio.file.Path prefsDir = java.nio.file.Files.createTempDirectory("ofa-prefs");
    Prefs.init(prefsDir);
    Feature leapF = lib.features.stream().filter(f -> f.title.equals("Leap Menu")).findFirst().orElseThrow();
    Prefs.setFavourite(leapF, true);
    check(lib.favourites(null).contains(leapF) && lib.favourites(sh).isEmpty(), "starred feature is in favourites");
    Prefs.init(prefsDir);
    check(Prefs.isFavourite(leapF), "favourites survive a restart");
    Topics.Place home = leapF.place;
    Topics.Place mining = Topics.find("Mining", "General");
    Prefs.move(leapF, mining);
    check(leapF.place.equals(mining) && Prefs.isMoved(leapF) && lib.in(Topics.MINING, null, null).contains(leapF), "moved feature shows in its new category");
    Prefs.init(prefsDir);
    Library lib2 = Library.build(List.of(rc, sh, sbo, bu, od, sb));
    Feature leap2 = lib2.features.stream().filter(f -> f.title.equals("Leap Menu")).findFirst().orElseThrow();
    check(leap2.place.equals(mining) && leap2.autoPlace.equals(home), "the move is kept after the menu is rebuilt");
    Prefs.move(leap2, null);
    check(leap2.place.equals(home) && !Prefs.isMoved(leap2), "put back where it started");
    Prefs.init(prefsDir);
    Library lib3 = Library.build(List.of(rc, sh, sbo, bu, od, sb));
    check(lib3.features.stream().filter(f -> f.title.equals("Leap Menu")).findFirst().orElseThrow().place.equals(home), "and stays put back");
    Prefs.setFavourite(leap2, false);
    check(!Prefs.isFavourite(leapF), "unstar");

    System.out.println("Backups:");
    java.nio.file.Path bcfg = java.nio.file.Files.createTempDirectory("ofa-bcfg");
    java.nio.file.Files.createDirectories(bcfg.resolve("skyhanni/repo/items"));
    java.nio.file.Files.writeString(bcfg.resolve("skyhanni/config.json"), "{\"a\":1}");
    java.nio.file.Files.writeString(bcfg.resolve("skyhanni/repo/items/x.json"), "{}");
    java.nio.file.Files.write(bcfg.resolve("skyhanni/pic.png"), new byte[10]);
    java.nio.file.Files.writeString(bcfg.resolve("odin.json"), "original");
    java.nio.file.Files.writeString(bcfg.resolve("other.json"), "not ours");
    java.nio.file.Files.writeString(bcfg.resolve("odinextra.json"), "not odin");
    Backups.init(bcfg);
    String name = Backups.create(List.of("skyhanni", "odin"), false);
    Set<String> entries = new TreeSet<>();
    try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(bcfg.resolve("oneforall/backups/" + name).toFile())) { z.stream().forEach(e -> entries.add(e.getName())); }
    check(entries.equals(new TreeSet<>(List.of("odin.json", "skyhanni/config.json"))), "backup has the mods' settings and nothing else: " + entries);
    check(Backups.list().size() == 1 && Backups.covered(List.of("skyhanni", "odin")).equals(List.of("odin.json", "skyhanni/")), "listed: " + Backups.covered(List.of("skyhanni", "odin")));
    java.nio.file.Files.writeString(bcfg.resolve("odin.json"), "changed");
    Backups.restoreOnNextLaunch(name);
    check(name.equals(Backups.pendingRestore()), "restore waits for the next start");
    Backups.cancelRestore();
    check(Backups.pendingRestore() == null, "and can be cancelled");
    Backups.restoreOnNextLaunch(name);
    Backups.applyPendingRestore(bcfg);
    check(java.nio.file.Files.readString(bcfg.resolve("odin.json")).equals("original"), "restore puts the file back");
    check(Backups.pendingRestore() == null, "restore runs once");
    check(Backups.list().stream().anyMatch(b -> b.name().contains("before-restore")), "the files it replaced were backed up first");
    // A tampered zip can't write outside config/ or into our own folder
    java.nio.file.Path evil = bcfg.resolve("oneforall/backups/evil.zip");
    try (java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(evil))) {
      for (String e : List.of("../escaped.txt", "oneforall/restore-on-launch.txt", "odin.json")) { zo.putNextEntry(new java.util.zip.ZipEntry(e)); zo.write("evil".getBytes()); zo.closeEntry(); }
    }
    Backups.restoreOnNextLaunch("evil.zip");
    Backups.applyPendingRestore(bcfg);
    check(!java.nio.file.Files.exists(bcfg.getParent().resolve("escaped.txt")) && Backups.pendingRestore() == null, "zip entries outside config/ or in oneforall/ are skipped");
    Backups.restoreOnNextLaunch("../../outside.zip");
    Backups.applyPendingRestore(bcfg);
    check(java.nio.file.Files.readString(bcfg.resolve("odin.json")).equals("evil"), "(the normal entry in it was restored)");

    // Search ranking
    System.out.println("Search:");
    List<Setting> all = new ArrayList<>(); all.addAll(rc.settings); all.addAll(sh.settings); all.addAll(sbo.settings);
    String q = "waypoints"; String[] terms = {q};
    List<Setting> hits = all.stream().filter(s -> s.matches(terms)).sorted(Comparator.comparingInt(s -> s.rank(q, terms))).toList();
    System.out.println("  'waypoints' -> " + hits.stream().map(s -> s.mod.name + ":" + s.name).toList());
    check(hits.size() == 2, "finds the SkyHanni and SBO waypoint settings");

    { // Everything written about a feature or its options is searched, and the best match comes first
      ModEntry m = new ModEntry("skyhanni", "SkyHanni"), b = new ModEntry("butcher", "Butcher");
      java.util.function.BiFunction<String, String, Setting> mk = (label0, desc) -> { boolean[] v = {false}; return Setting.toggle(m, label0, desc, "", () -> v[0], x -> v[0] = x); };
      Setting kick = mk.apply("Kick Duration", "Shows how long you have to wait. Useful when a lobby is full."); kick.primary = true;
      Setting rats = mk.apply("Rat Finder", "Highlights hidden mobs."); rats.primary = true;
      Setting crown = mk.apply("Crown of Avarice", "Shows its counter."); crown.primary = true;
      Setting hour = mk.apply("Per hour", "Your coins per hour.\nResets when no rat is killed for a while.");
      m.settings.add(kick.place(List.of("Misc"), List.of("Kick Duration"))); m.settings.add(rats.place(List.of("Misc"), List.of("Rat Finder")));
      m.settings.add(crown.place(List.of("Misc"), List.of("Crown of Avarice"))); m.settings.add(hour.place(List.of("Misc"), List.of("Crown of Avarice")));
      Setting note = Setting.toggle(b, "Reaper", "Butcher has no descriptions to read.", "", () -> false, x -> {}); note.placeholder = true; b.settings.add(note.place(List.of(), List.of()));
      Library found0 = Library.build(List.of(m, b));
      java.util.function.Function<String, List<String>> found = s -> found0.search(s, null).stream().map(f -> f.title).toList();
      check(found.apply("lobby").equals(List.of("Kick Duration")), "a word in a feature's description: " + found.apply("lobby"));
      check(found0.match(found0.search("lobby", null).get(0)).text().equals("Useful when a lobby is full."), "shows the sentence that matched");
      check(found.apply("coins").equals(List.of("Crown of Avarice")), "a word in an option's description: " + found.apply("coins"));
      Search.Match why = found0.match(found0.search("coins", null).get(0));
      check(why.option() == hour && why.text().equals("Per hour: Your coins per hour."), "says which option: " + why.text());
      check(found.apply("rat").equals(List.of("Rat Finder", "Crown of Avarice", "Kick Duration")), "whole words before 'duRATion': " + found.apply("rat"));
      Setting rate = mk.apply("Refresh Rate", "How often it updates."); rate.primary = true;
      m.settings.add(rate.place(List.of("Misc"), List.of("Refresh Rate"))); Library more = Library.build(List.of(m, b));
      check(more.search("rat", null).stream().map(f -> f.title).toList().equals(List.of("Rat Finder", "Refresh Rate", "Crown of Avarice", "Kick Duration")), "then the start of a word in a name: " + more.search("rat", null));
      check(found0.match(found0.search("per hour", null).get(0)).text().startsWith("Per hour: "), "an option found by its name says so");
      check(found.apply("crown coins").equals(List.of("Crown of Avarice")) && found.apply("COINS  hour").size() == 1, "words from the name and an option together, any case");
      check(found.apply("skyhanni lobby").equals(List.of("Kick Duration")), "a mod's name plus a word");
      check(found.apply("lobby coins").isEmpty() && found.apply("zzz").isEmpty(), "every word has to match the same feature");
      check(found.apply("descriptions").isEmpty() && found.apply("butcher").equals(List.of("Reaper")), "stand-in descriptions aren't searched");
      check(found0.search("rat", b).isEmpty() && found0.search("rat", m).size() == 3, "only one mod's");
    }

    { // A page that starts with its own switch (SkyHanni's Tunnel Maps) is one feature, not a card called "Enable" and loose ones
      ModEntry m = new ModEntry("skyhanni", "SkyHanni"); boolean[] v = new boolean[4]; String[] n = {"Enable", "Auto Commission", "Compact Gemstone", "Fetchur Solver"};
      for (int k = 0; k < 4; k++) { int j = k; Setting t = Setting.toggle(m, n[k], "", "", () -> v[j], b -> v[j] = b); t.primary = k == 0 || k == 3; m.settings.add(t.place(k == 3 ? java.util.List.of("Mining", "Dwarven") : java.util.List.of("Mining", "Tunnel Maps"), java.util.List.of())); }
      java.util.List<Impl> built = Featurizer.build(m);
      check(built.size() == 2 && built.get(0).title.equals("Tunnel Maps") && built.get(0).options.size() == 2 && built.get(1).title.equals("Fetchur Solver"), "a page with its own switch is one feature: " + built);
    }
    System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
    System.exit(failures == 0 ? 0 : 1);
  }
}
