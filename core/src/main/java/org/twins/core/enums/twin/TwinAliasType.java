package org.twins.core.enums.twin;


public enum TwinAliasType {

    D, C, B, S, M;
    // T, K - per-user / per-business-account space alias types, retired: the space alias uses the single S
    //        register (one counter per space, the class owner type does not matter). The twin_alias_type
    //        dictionary rows stay in place for possible legacy rows (FK twin_alias_twin_alias_type_id_fkey).

    public static final String _D = "D"; // Domain key is uniq, so given type of alias is also uniq even between all registered domains
    public static final String _C = "C"; // Twin class key is uniq only in given domain. That is why such kind of alias can be duplicated between different domains.
    public static final String _B = "B"; // This alias is differ from domain class alias because it is uniq only inside BA inside some domain. Different BA can have same aliases in domain. For example PROJECT-1 in BA1 and PROJECT-1 in BA2 will refer to different twins.
    //If some twin class was marked as alias_space then all twiins of given type should have uniq key (inside domain).
    public static final String _S = "S"; // Space alias: one sequential register per space (space.alias_counter), every twin inside the space gets the next number regardless of the class owner type. Uniq per domain (see twin_alias_d_c_s index). The space twin itself carries no S alias.
    //public static final String _T = "T"; // retired with the T enum constant
    //public static final String _K = "K"; // retired with the K enum constant
    public static final String _M = "M"; // Row storing a main alias value produced by the twin class alias generator when it differs from every allocated system alias (stored under twin_alias_d_c_s, i.e. unique per domain). The main alias itself may be any system alias value, so its uniqueness scope follows the source alias: B - per domain + business account, D/C/S - per domain
}
