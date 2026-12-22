package com.creuzerm.printimposer.imposition

data class HelpTopic(
    val id: String,
    val title: String,
    val mode: ImpositionMode?,
    val summary: String,
    val whenToUse: String,
    val example: String,
)

data class NavigationGuideItem(
    val mode: ImpositionMode,
    val title: String,
    val shortDescription: String,
)

/**
 * Centralized, vendor-neutral help catalog covering every imposition mode and key option.
 */
object ImpositionHelpCatalog {

    val navigationGuide: List<NavigationGuideItem> = listOf(
        NavigationGuideItem(
            mode = ImpositionMode.POSTER,
            title = "Poster Tiling",
            shortDescription = "Split a large image or PDF page across multiple sheets with overlap and trim marks.",
        ),
        NavigationGuideItem(
            mode = ImpositionMode.BOOKLET,
            title = "Booklet & Signatures",
            shortDescription = "Impose multi-page PDFs into 2-up spreads or multi-signature stacks for sewing.",
        ),
        NavigationGuideItem(
            mode = ImpositionMode.NUP,
            title = "Half-Page & N-Up",
            shortDescription = "Place 2, 4, 6, 9, or custom pages per sheet (sequential, repeat, or cut-and-stack).",
        ),
        NavigationGuideItem(
            mode = ImpositionMode.ZINE,
            title = "Folded Zines & Cards",
            shortDescription = "One-sheet 8-page mini-zines, 4-up quarto signatures, and French-fold cards.",
        ),
    )

    val topics: List<HelpTopic> = listOf(
        HelpTopic(
            id = "poster_tiling",
            title = "Poster Tiling & Overlap",
            mode = ImpositionMode.POSTER,
            summary = "Splits one page across an R×C grid of sheets with overlap bands and crop marks.",
            whenToUse = "Use when printing wall art, patterns, or signs larger than your printer's paper.",
            example = "A 2×2 Letter grid with 10 mm overlap creates a ~16×20 in poster ready to trim and tape.",
        ),
        HelpTopic(
            id = "poster_sizing_mode",
            title = "Grid vs. Scale %",
            mode = ImpositionMode.POSTER,
            summary = "Grid fits artwork into exact columns×rows; Scale % enlarges by a fixed percentage.",
            whenToUse = "Choose Grid for a known sheet count, or Scale % when true-to-scale dimensions matter.",
            example = "200% scale doubles linear width and height (4× area) and calculates sheets automatically.",
        ),
        HelpTopic(
            id = "booklet_signatures",
            title = "Single Booklet vs. Multi-Signature",
            mode = ImpositionMode.BOOKLET,
            summary = "Single Booklet folds all pages together; Multi-Signature splits thick books into sewn groups.",
            whenToUse = "Use Single Booklet under ~32 pages, or Multi-Signature (16–24 pp each) for thick books.",
            example = "A 64-page document as 16-page signatures produces 4 separate 4-sheet folded bundles.",
        ),
        HelpTopic(
            id = "booklet_flyleaves_creep",
            title = "Flyleaves & Creep Compensation",
            mode = ImpositionMode.BOOKLET,
            summary = "Flyleaves add blank inside covers; Creep shifts inner sheets inward to counter fold bulge.",
            whenToUse = "Enable flyleaves for bound covers; add 1–3 mm creep on thick paper signatures.",
            example = "In a 24-page signature on heavy stock, 2 mm creep keeps inner margins aligned after trimming.",
        ),
        HelpTopic(
            id = "booklet_output_style",
            title = "2-Up Spreads vs. Shuffled Singles",
            mode = ImpositionMode.BOOKLET,
            summary = "2-Up Spreads prints directly duplex; Shuffled Singles feeds external booklet print drivers.",
            whenToUse = "Keep 2-Up Spreads for direct printing; choose Shuffled Singles only for driver booklet mode.",
            example = "Shuffled Singles reorders 16 pages so a standard 1-signature driver outputs two 8-pp sigs.",
        ),
        HelpTopic(
            id = "nup_ordering",
            title = "Half-Page & Cut-and-Stack Ordering",
            mode = ImpositionMode.NUP,
            summary = "Sequential fills left-to-right; Repeat copies one page; Cut & Stack keeps stacks in order.",
            whenToUse = "Use Cut & Stack for half-page planners or flashcards cut cleanly with a paper trimmer.",
            example = "Cut & Stack puts pages 1–50 in stack A and 51–100 in stack B so one cut finishes the deck.",
        ),
        HelpTopic(
            id = "zine_mini_8pp",
            title = "8-Page Mini-Zine & Quarto",
            mode = ImpositionMode.ZINE,
            summary = "Arranges 8 pages on one single-sided sheet (fold + slit) or a 4-up duplex quarto sheet.",
            whenToUse = "Pick 8-Page Mini-Zine for single-sided pocket booklets; Quarto for double-sided 4-up.",
            example = "Print the 8-Page Mini-Zine, fold lengthwise, cut the center slit, and fold into a booklet.",
        ),
    )

    private val byId = topics.associateBy { it.id }

    fun find(id: String): HelpTopic? = byId[id]

    fun topicsFor(mode: ImpositionMode): List<HelpTopic> = topics.filter { it.mode == mode }
}
