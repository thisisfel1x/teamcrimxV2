package de.fel1x.teamcrimx.crimxapi.cosmetic;

public enum CosmeticCategory {

    BOOT("Schuh", "selectedBoot"),
    EFFECT("Effekt", "selectedEffect"),
    GADGETS("Gadget", "selectedGadgets"),
    PET("Pet", "selectedPet"),
    WIN_ANIMATION("Siegesanimation", "selectedWin_animation");

    private final String plainName;
    private final String selectedKey;

    CosmeticCategory(String plainName, String selectedKey) {
        this.plainName = plainName;
        this.selectedKey = selectedKey;
    }

    public String getPlainName() {
        return this.plainName;
    }

    /**
     * @return field of the cosmetic document which stores the selected cosmetic of this category
     */
    public String getSelectedKey() {
        return this.selectedKey;
    }
}
