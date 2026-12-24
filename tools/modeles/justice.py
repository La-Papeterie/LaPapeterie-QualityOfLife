# Police (Multimédia) : menottes.
bracelet = lambda x: [tube(arc((x, 8, 8), 2.7, a, a + 180, ((1, 0, 0), (0, 1, 0)), 16), .42, 'inox', 12) for a in (0, 180)] + [box(x - .9, 10.2, 7.3, x + .9, 11.7, 8.7, 'chrome', .25), cyl((x, 11, 7.32), .3, .12, 'noir', FRONT, 14)]
maillon = lambda x, plat: tube(arc((x, 8, 8), .62, 0, 360, ((1, 0, 0), (0, 0, 1) if plat else (0, 1, 0)), 14), .17, 'chrome', 8, (False, False))
asset('item_menottes', bracelet(4.1) + bracelet(11.9) + [maillon(7.1 + k * .9, k % 2) for k in range(3)], 256, (), neutre((8, 8, 8), 17), neutre=True)
