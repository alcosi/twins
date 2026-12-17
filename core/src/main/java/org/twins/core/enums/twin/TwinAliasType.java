package org.twins.core.enums.twin;


public enum TwinAliasType {

    D, C, B, S, T, K, M;

    public static final String _D = "D"; // Domain key is uniq, so given type of alias is also uniq even between all registered domains
    public static final String _C = "C"; // Twin class key is uniq only in given domain. That is why such kind of alias can be duplicated between different domains.
    public static final String _B = "B"; // This alias is differ from domain class alias because it is uniq only inside BA inside some domain. Different BA can have same aliases in domain. For example PROJECT-1 in BA1 and PROJECT-1 in BA2 will refer to different twins.
//If some twin class was marked as alias_space then all twiins of given type should have uniq key (inside domain).
    public static final String _S = "S"; // Space for owner type domain
    public static final String _T = "T"; // Space for owner type domainUser (uniq per domain + user, see twin_alias_t index)
    public static final String _K = "K"; // Space for owner type domainBusinessAccount (uniq per domain + business account, see twin_alias_b_k index)
    public static final String _M = "M"; // Row storing a main alias value produced by the twin class alias generator when it differs from every allocated system alias (stored under twin_alias_d_c_s, i.e. unique per domain). The main alias itself may be any system alias value, so its uniqueness scope follows the source alias: B/K - per domain + business account, T - per domain + user, D/C/S - per domain
}
