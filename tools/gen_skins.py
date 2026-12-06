"""Generates the alternative house designs sold in the shop, with the Codex CLI image tool (see gen_art.py).

Each house gets one sheet art/sheets/skin_<look>.png: 2 columns (day, night) x 2 rows (design 1, design 2).
Cut them with `python tools/cut.py` into house_<look>_s<design>_<0|1>.

    python tools/gen_skins.py              # everything missing
    python tools/gen_skins.py tea cinema   # only these
"""
import sys
from concurrent.futures import ThreadPoolExecutor

from gen_art import HEAD, OBJ, VIEW, run

SKINS = {
    "tea": ("a round greenhouse tea pavilion of glass panes in a white iron frame with a copper dome, potted tea bushes inside, a little stone path",
            "a small mountain tea hut of dark wood with a thick thatched roof, a stone lantern, a bamboo fence and a tiny stone basin with water"),
    "gym": ("a wooden martial-arts dojo with a sloped grey tiled roof, a veranda with a hanging punching bag and a rack of wooden staffs",
            "a sporty boathouse of blue painted planks by a little wooden dock, crossed oars over the door, a small rowing boat at the dock"),
    "burrow": ("a mushroom house: a giant red mushroom cap with white spots as the roof, a round wooden door and small windows in the thick stem, a tiny fence",
               "a little stone cottage with a green turf roof full of flowers, a round window like a big gold coin, a small vegetable patch and a wheelbarrow"),
    "tower": ("a small round observatory: a white stone base with a big silver dome, a long brass telescope poking out of the open slit, a spiral stair outside",
              "a slender spire of pale blue crystal on a round mossy stone base, tiny floating lights around the tip, an arched silver door"),
    "tavern": ("a cosy log-cabin inn with a wide porch, a rocking chair, hanging lanterns and a sign shaped like a wagon wheel (NO letters)",
               "a small stone keep turned into a tavern: grey stone walls, a round corner turret with a plain red flag, a heavy wooden door, barrels"),
    "studio": ("a little retro diner-style house shaped like a jukebox: a rounded arched top with colourful glowing stripes, chrome trim, a round door",
               "a white wooden bandstand-cottage with a round roof, big open doors showing a small piano inside, a music-note weathervane"),
    "desk": ("a short white-and-red striped lighthouse with a small attached cottage, a round lamp room on top, a writing desk visible in the window",
             "a little house shaped like an old typewriter: a cream metal body as walls, round keys as porch steps, a big sheet of paper sticking out of the roof like a sail"),
    "reading": ("a treehouse library built into a big leafy oak: a wooden cabin among the branches, a rope ladder, a little balcony with a stack of books",
                "a cosy round stone library tower with a domed copper roof, a big round stained-glass window with flower patterns only, a chimney of stacked books"),
    "cinema": ("an open-air cinema in a red-and-white striped circus tent, a film projector on a little pole in front, strings of bunting",
               "a grand art-deco movie palace with golden trim, a tall vertical sign covered only in light bulbs (NO letters), a red carpet at the door"),
    "workshop": ("a round potter's hut with a clay chimney and a kiln beside it, shelves of glazed pots under a wide eave, a spinning wheel by the door",
                 "a colourful painted wooden wagon-workshop on wheels with a striped awning, bunting of cloth flags, crates of tools and a little easel outside"),
    "office": ("a small village post station of red brick with a wooden porch, a row of pigeonholes visible in the big window, a post horn emblem over the door (NO letters), a bicycle with a basket",
               "a tiny white town hall with a clock tower (clock face without numbers), stone steps, two lamps by the door, a flag on the tower"),
    "store": ("a cosy house shaped like a huge old wooden treasure chest with brass corners and a curved lid for a roof, a little door and round window in its front, a padlock-shaped lantern (NO letters)",
              "a small wooden granary on mushroom-shaped stone stilts with a thatched roof, a ladder to its door, sacks and jars stacked under the eave"),
    "nest": ("a cosy cottage whose roof is a big soft quilted pillow with tassels at the corners, a round window under a striped awning like a nightcap, "
             "a lantern with a crescent-moon cut-out by the door and a small wooden bench with a folded blanket",
             "a small round stone stargazing tower with a white dome and a brass telescope peeking out of its slit, a star-shaped weathervane, "
             "a ladder to a little balcony and a lantern by the door"),
    "nook": ("a cosy little house shaped like a huge glass jam jar with a checked cloth cap tied with string as its roof, warm amber light glowing through the glass walls, "
             "a small wooden door and a tiny chimney poking through the cloth, a little paper label on the jar left blank (NO letters)",
             "a cosy little house shaped like a giant grey felt boot (valenok) lying on the grass with a small roof on its top opening, a round door and a window in its side, "
             "a red knitted scarf hung along its edge and a lantern by the door"),
    "ferry": ("a cosy little round house shaped like a big old globe on a brass stand: the globe is the house with painted blue seas and green-beige lands, "
              "a small round door and round windows cut into it, a little curved roof like a meridian ring, steps up to the door, a lantern by the steps",
              "a cosy little house shaped like a huge thick open book standing upright like a tent: the cover as the roof in deep red with gold corners, "
              "pages as cream walls with a small arched door and two windows, a ribbon bookmark hanging down by the door, blank pages (NO letters)"),
    "garden": ("a cosy little house shaped like a giant old tin watering can lying on the grass: a small round door and a window in its side, "
               "the spout as a little chimney with a curl of smoke, the handle arching over the roof, flowers growing around its base, a lantern by the door",
               "a cosy little house inside a huge terracotta flower pot: the pot as the round walls with a small arched door and two windows, "
               "a roof of big green leaves with a tall pink peony bloom on top, a few daisies by the step and a lantern on a hook"),
    "lodge": ("a little log cabin raised on tall wooden stilts above the grass, a ladder up to a small porch with a lantern, a pointed shingle roof with moss",
              "a wooden forest watchtower with a cosy closed cabin on top, a pitched roof, a lantern in the window, a long ladder and a small woodshed at its foot"),
    "gate": ("a little wayside rest stop: an open wooden shelter with a thatched roof over a bench, a backpack and a walking stick leaning on it, "
             "a lantern on a post, a mossy milestone with blank faces and a small water pump",
             "a round canvas cartographer's tent with a striped awning on poles, a big brass compass on a stand by the entrance, "
             "rolled maps in a wicker basket and a small folding table with a lantern"),
}


def prompt(a, b):
    return HEAD + f"""Image: two different buildings for a cozy village map, each shown by day and by night.
{OBJ}
{VIEW}
Layout: 2 columns x 2 rows of equal cells on a flat solid pure magenta (#FF00FF) background. One building per cell, centered, standing on a small
patch of grass, with clear margin; nothing touches the cell borders. No grid lines, no shadows on the background.
Left column: by day, windows show dark glass. Right column: EXACTLY the same building as on its left, same size and position, by night:
every window glows warm yellow-orange, lanterns are lit, the walls a bit darker and bluish.
Top row building: {a}.
Bottom row building: {b}."""


def main():
    want = sys.argv[1:]
    jobs = [(f"skin_{k}", prompt(a, b)) for k, (a, b) in SKINS.items() if not want or k in want]
    with ThreadPoolExecutor(3) as ex:
        list(ex.map(run, jobs))


if __name__ == "__main__":
    main()
