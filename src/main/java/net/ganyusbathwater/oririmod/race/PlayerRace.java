package net.ganyusbathwater.oririmod.race;

import net.ganyusbathwater.oririmod.combat.Element;

public enum PlayerRace {
    HUMAN(Element.PHYSICAL, 1.0F, false),
    ELF(Element.NATURE, 1.0F, true),
    FELINE(Element.NATURE, 1.0F, false),
    RABBIT(Element.NATURE, 1.0F, false),
    LAMIA(Element.EARTH, 1.0F, false),
    ARACHNE(Element.DARKNESS, 1.125F, true),
    FAIRY(Element.NATURE, 1.0F / 1.8F, true),
    DRYAD(Element.NATURE, 1.0F, true),
    DWARF(Element.EARTH, 1.0F / 1.8F, false),
    WARDEN(Element.DARKNESS, 3.0F / 1.8F, false),
    KITSUNE(Element.FIRE, 1.0F, false),
    MERMAID(Element.WATER, 1.0F, false),
    SILENT_NEREID(Element.WATER, 1.0F, false),
    GOBLIN(Element.EARTH, 0.75F, true),
    ORC(Element.EARTH, 1.25F, false),
    LIZARD(Element.WATER, 1.0F, false),
    MUSHROOM(Element.NATURE, 0.75F, true);

    private final Element element;
    private final float scale;
    private final boolean hasElvenEars;

    PlayerRace(Element element, float scale, boolean hasElvenEars) {
        this.element = element;
        this.scale = scale;
        this.hasElvenEars = hasElvenEars;
    }

    public Element getElement() {
        return element;
    }

    public float getScale() {
        return scale;
    }

    public boolean hasElvenEars() {
        return hasElvenEars;
    }
}
