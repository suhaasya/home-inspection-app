package com.homeinspection.common.id;

public enum IdPrefix {
    USR("usr"),
    RTK("rtk"),
    CMP("cmp"),
    INS("ins"),
    SEC("sec"),
    ITM("itm"),
    DEF("def"),
    SNP("snp"),
    PHO("pho"),
    PDF("pdf"),
    REQ("req"),
    IDK("idk");

    private final String value;

    IdPrefix(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
