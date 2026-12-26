package com.kodraliu.localrock.shared.vacuum.map

/** Type/subtype pairs observed for all 21 S7 MaxV picker choices. Sizes are LocalRock starting
 * sizes based on saved footprints, not claims about OEM defaults or firmware size limits. */
data class FurnitureKind(val type: Int, val subtype: Int, val label: String, val widthMm: Int, val depthMm: Int)

val FURNITURE_CATALOG: List<FurnitureKind> = listOf(
    FurnitureKind(45, 2, "Wide bed", 2400, 2400),
    FurnitureKind(45, 1, "Narrow bed", 1200, 2400),
    FurnitureKind(43, 0, "TV stand", 1000, 400),
    FurnitureKind(46, 3, "Multi-seat sofa", 2000, 836),
    FurnitureKind(46, 2, "Double sofa", 2000, 1000),
    FurnitureKind(46, 1, "Single sofa", 1000, 1000),
    FurnitureKind(46, 4, "Left chaise sofa", 2000, 800),
    FurnitureKind(46, 5, "Right chaise sofa", 2000, 806),
    FurnitureKind(47, 0, "Dining set", 1200, 800),
    FurnitureKind(48, 2, "Square table", 1500, 1500),
    FurnitureKind(48, 1, "Coffee table", 1200, 900),
    FurnitureKind(49, 0, "Shoe rack", 1000, 400),
    FurnitureKind(51, 0, "Wardrobe", 2500, 700),
    FurnitureKind(50, 0, "Nightstand", 400, 400),
    FurnitureKind(52, 0, "Litter box", 350, 500),
    FurnitureKind(53, 0, "Enclosed litter box", 500, 700),
    FurnitureKind(54, 0, "Pet cage", 400, 400),
    FurnitureKind(55, 0, "Pet bed", 411, 400),
    FurnitureKind(56, 0, "Pet bowls", 300, 150),
    FurnitureKind(57, 0, "Floor mirror", 400, 300),
    FurnitureKind(58, 0, "Cat tower", 400, 400),
    FurnitureKind(45, 3, "Baby crib", 800, 1400),
    FurnitureKind(44, 0, "Toilet", 450, 700),
    FurnitureKind(59, 0, "Dog potty", 500, 650),
    FurnitureKind(60, 0, "Squat toilet", 500, 900),
    FurnitureKind(61, 0, "Bathtub", 800, 1600),
    FurnitureKind(62, 0, "Storage cabinet", 1000, 450),
    FurnitureKind(63, 0, "Leisure chair", 800, 800),
    FurnitureKind(64, 0, "Swivel chair", 650, 650),
    FurnitureKind(65, 0, "Lounger", 800, 1700),
    FurnitureKind(66, 0, "Bar stool", 450, 450),
    FurnitureKind(67, 0, "Side table", 500, 500),
    FurnitureKind(68, 0, "Potted plant", 450, 450),
    FurnitureKind(69, 0, "Weight scale", 350, 350),
    FurnitureKind(70, 0, "Fence", 1200, 200),
    FurnitureKind(71, 0, "Climbing frame", 900, 900),
    FurnitureKind(72, 0, "Exercise equipment", 800, 1500),
    FurnitureKind(73, 0, "Fan", 400, 400),
)

fun furnitureKind(type: Int, subtype: Int): FurnitureKind? =
    FURNITURE_CATALOG.firstOrNull { it.type == type && it.subtype == subtype }
