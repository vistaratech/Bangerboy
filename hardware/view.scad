// Pictures of the case. Run case.py first. scene: "closed", "bottom", "apart", "inside" or "plate"
scene = "closed";
apart = scene == "apart" ? 1 : 0;
module part(name, c) { color(c) import(str("check/", name, ".stl"), convexity = 10); }
module keycap() {
    part("keycap", "#FEF5E1");
    translate([0, -14 * apart, 8 * apart]) part("panel-front-blue", "#154586");
    translate([-14 * apart, 0, 8 * apart]) part("panel-left-red", "#ED4027");
    translate([14 * apart, 0, 8 * apart]) part("panel-right-amber", "#FEB31D");
    translate([0, 0, 10 * apart]) {
        part("oled", "#101418");
        // What the screen shows when the app is connected.
        color("#7fe3ff") translate([0, 4.2, 29.12]) {
            for (x = [-3.7, 3.7]) translate([x - 2, -1.2, 0]) cube([4, 5.6, 0.05]);
            translate([0, -4.4, 0]) linear_extrude(0.05) text("READY", size = 1.5, halign = "center", font = "Courier New:style=Bold");
        }
    }
    translate([0, 0, 18 * apart]) part("screen-frame", "#141414");
}
module boards() {
    part("relay", "#2468c8");
    part("esp32", "#303030");
    part("cable", "#8a8a8a");
    part("tie-1", "#f2f2f2"); part("tie-2", "#f2f2f2");
}
if (scene == "closed") {
    keycap(); part("plate", "#2b2b2b"); part("cable", "#8a8a8a");
    // A 10 rupee coin, 27 mm across, to show the size.
    translate([-12, -52, 0]) { color("#c9a648") cylinder(d = 27, h = 1.8, $fn = 80); color("#d9d9d9") cylinder(d = 17, h = 1.85, $fn = 60); }
}
if (scene == "bottom") { keycap(); part("plate", "#3a3a3a"); part("cable", "#8a8a8a"); }
if (scene == "apart") {
    translate([0, 0, 46]) keycap();
    boards();
    translate([0, 0, -26]) part("plate", "#2b2b2b");
}
if (scene == "inside") rotate([180, 0, 0]) { part("keycap", "#FEF5E1"); boards(); }
if (scene == "plate") part("plate", "#4a4a4a");
