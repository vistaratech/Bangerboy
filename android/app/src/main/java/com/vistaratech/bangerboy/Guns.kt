package com.vistaratech.bangerboy

import androidx.annotation.RawRes

enum class Mode(val id: String, val label: String) {
    Auto("auto", "Auto"),
    Burst("burst", "Burst"),
    Single("single", "Single");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: Auto
    }
}

enum class GunColor { Red, Amber, Blue, Green }

/**
 * [periodMs] is the time between shots. [onMs] is how long the kit stays on for each shot.
 * Pixel art: "#" main colour, "a" second colour, "." empty. [muzzle] is the row the flash comes from.
 * The same guns are in app/src/guns.js for the website.
 */
data class Gun(
    val id: String,
    val name: String,
    val kind: String,
    val color: GunColor,
    @param:RawRes val sound: Int,
    val modes: List<Mode>,
    val periodMs: Int,
    val onMs: Int,
    val mag: Int,
    val muzzle: Int,
    val art: List<String>,
) {
    fun shots(mode: Mode) = when (mode) {
        Mode.Auto -> mag
        Mode.Burst -> 3
        Mode.Single -> 1
    }

    fun modeFor(preferred: Mode) = if (preferred in modes) preferred else modes.first()
}

val GUNS = listOf(
    Gun(
        id = "ak47", name = "AK-47", kind = "Assault rifle", color = GunColor.Red, sound = R.raw.ak47,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 100, onMs = 50, mag = 30, muzzle = 3,
        art = listOf(
            ".........########.............",
            "........##########........#...",
            "aa.....###########aaaaa...#...",
            "aaaaaa########################",
            "aaaaaaa###########aaaaa.......",
            "aaaa....aa.##.###.............",
            "aa.....aa...#.####............",
            "......aa......####............",
            "...............####...........",
            "................####..........",
        ),
    ),
    Gun(
        id = "m416", name = "M416", kind = "Assault rifle", color = GunColor.Blue, sound = R.raw.m416,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 86, onMs = 40, mag = 30, muzzle = 3,
        art = listOf(
            "..........######..............",
            "...........####...............",
            ".......################..#....",
            "####.#########aaaaaaaaa#######",
            "##############aaaaaaaaa.......",
            "####....##.#.###..##..........",
            "###....##..#.###..##..........",
            ".......##....####.............",
            "..............###.............",
        ),
    ),
    Gun(
        id = "scarl", name = "SCAR-L", kind = "Assault rifle", color = GunColor.Amber, sound = R.raw.scarl,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 96, onMs = 44, mag = 30, muzzle = 3,
        art = listOf(
            "........#...........#.........",
            ".......#################......",
            ".###..aaaaaaaaaaaaaaaaaa..#...",
            "#####aaaaaaaaaaaaaaaaaa#######",
            "#######aaaaaaaaaaaaaaaa.......",
            "#####...##.##.###.............",
            ".###...##...#.###.............",
            "......##......####............",
            "..............####............",
        ),
    ),
    Gun(
        id = "groza", name = "GROZA", kind = "Bullpup rifle", color = GunColor.Green, sound = R.raw.groza,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 80, onMs = 40, mag = 30, muzzle = 4,
        art = listOf(
            "..........#########...........",
            ".........##.......##..........",
            "##..#################.........",
            "#####################aa.......",
            "##############################",
            "####.####aaaaaaaaaaaaa########",
            "###..####...##.#..##..........",
            "......####..##....##..........",
            ".......####.##................",
            "........###...................",
        ),
    ),
    Gun(
        id = "m249", name = "M249", kind = "Machine gun", color = GunColor.Red, sound = R.raw.m249,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 75, onMs = 37, mag = 100, muzzle = 3,
        art = listOf(
            "..............####............",
            "..........#######..#.....#....",
            "####.##################..#....",
            "##############################",
            "##############aaaaa####.......",
            "####....#.aaaaaaa....##.......",
            "##.....##.aaaaaaa...#..#......",
            "......##..aaaaaaa..#....#.....",
            "..........aaaaaaa.#......#....",
        ),
    ),
    Gun(
        id = "uzi", name = "UZI", kind = "Machine pistol", color = GunColor.Amber, sound = R.raw.uzi,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 48, onMs = 24, mag = 25, muzzle = 2,
        art = listOf(
            "......#.....##.....#..",
            ".....################.",
            ".....#################",
            "#######aaaaaaaaaaaa...",
            "#....######..##.......",
            "#.....####.#..#.......",
            "##....####..##........",
            "......####............",
            "......aaaa............",
            "......aaaa............",
            "......aaaa............",
        ),
    ),
    Gun(
        id = "vector", name = "VECTOR", kind = "Submachine gun", color = GunColor.Blue, sound = R.raw.vector,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 55, onMs = 26, mag = 19, muzzle = 4,
        art = listOf(
            ".........######...........",
            "..........####............",
            "......################....",
            "###..###################..",
            "##########################",
            "#.#....####aaaaaaaaa......",
            "#.#....###.#.aaaaaaa......",
            "###...###..##..aaaaa......",
            "......##.......###........",
            "...............###........",
            "...............###........",
        ),
    ),
    Gun(
        id = "ump45", name = "UMP45", kind = "Submachine gun", color = GunColor.Green, sound = R.raw.ump45,
        modes = listOf(Mode.Auto, Mode.Burst, Mode.Single),
        periodMs = 92, onMs = 42, mag = 25, muzzle = 3,
        art = listOf(
            ".......#............#.....",
            "......################....",
            "####.#################....",
            "#..#####aaaaaaaaaaa#######",
            "#..######aaaaaaaaaa.......",
            "#.#....###.#.###..........",
            "##....###..#.###..........",
            "......##.....###..........",
            ".............###..........",
            ".............###..........",
        ),
    ),
    Gun(
        id = "awm", name = "AWM", kind = "Sniper rifle", color = GunColor.Green, sound = R.raw.awm,
        modes = listOf(Mode.Single),
        periodMs = 1300, onMs = 180, mag = 5, muzzle = 4,
        art = listOf(
            "..........###......###..............",
            "..........############..............",
            "............#....#..................",
            "..aaa.....#############.............",
            "aaaaaaaaaa##########################",
            "aaaaaaaaaaaaaaaaaaaaaaaa............",
            "aaaa...aaaa..#.###..................",
            "aaa....aaa...#.###..................",
        ),
    ),
    Gun(
        id = "kar98k", name = "KAR98K", kind = "Bolt-action rifle", color = GunColor.Amber, sound = R.raw.kar98k,
        modes = listOf(Mode.Single),
        periodMs = 1250, onMs = 150, mag = 5, muzzle = 2,
        art = listOf(
            "..............................#.....",
            "...........#####..............##....",
            ".........###########################",
            "aaa...aaaaaaaaaaaaaaaaaaaaaaaa......",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaa.......",
            "aaaaaaaaa..#.#......................",
            "aaaaaa.....##.......................",
            "aaa.................................",
        ),
    ),
    Gun(
        id = "deagle", name = "DEAGLE", kind = "Pistol", color = GunColor.Red, sound = R.raw.deagle,
        modes = listOf(Mode.Single, Mode.Burst),
        periodMs = 250, onMs = 90, mag = 7, muzzle = 2,
        art = listOf(
            ".#................#.",
            "####################",
            "####################",
            "####.#.#############",
            ".#################..",
            "..#####..#..........",
            "..aaaa#.#.#.........",
            ".aaaaa..##..........",
            ".aaaaa..............",
            "aaaaa...............",
            "aaaaa...............",
            "######..............",
        ),
    ),
    Gun(
        id = "s12k", name = "S12K", kind = "Shotgun", color = GunColor.Blue, sound = R.raw.s12k,
        modes = listOf(Mode.Single, Mode.Burst),
        periodMs = 250, onMs = 130, mag = 5, muzzle = 2,
        art = listOf(
            "............................#.",
            "..........########..........##",
            "........######################",
            "####.##############aaaaaa.....",
            "###################aaaaaa.....",
            "#####...##.#.#####............",
            "###....##..#.#####............",
            "......##.....#####............",
            ".............######...........",
        ),
    ),
)
