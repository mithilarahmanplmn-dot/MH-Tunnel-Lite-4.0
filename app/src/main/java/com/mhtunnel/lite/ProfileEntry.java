package com.mhtunnel.lite;

/** Profile metadata points to a separately encrypted secret record. */
public final class ProfileEntry {
    public final String id;
    public final String name;
    public final String protocol;
    public final String serverId;
    public final String secretAlias;
    public final boolean isDefault;

    public ProfileEntry(String id, String name, String protocol, String serverId,
                        String secretAlias, boolean isDefault) {
        this.id = required(id, "id");
        this.name = required(name, "name");
        this.protocol = required(protocol, "protocol");
        this.serverId = required(serverId, "serverId");
        this.secretAlias = secretAlias == null ? "" : secretAlias;
        this.isDefault = isDefault;
        if (name.length() > 80 || protocol.length() > 24 || secretAlias.length() > 160)
            throw new IllegalArgumentException("Profile metadata is too long");
    }

    private static String required(String value, String field) {
        if (value == null || value.trim().isEmpty())
            throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }
}
