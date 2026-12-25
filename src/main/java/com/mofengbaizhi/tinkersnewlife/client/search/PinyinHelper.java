package com.mofengbaizhi.tinkersnewlife.client.search;

import com.mofengbaizhi.starall_lib.api.search.PinyinSearch;

public final class PinyinHelper {
    private PinyinHelper() {}
    public static boolean available() { return PinyinSearch.available(); }
    public static boolean matches(String text, String query) { return PinyinSearch.matches(text, query); }
    public static String normalize(String query) { return PinyinSearch.normalize(query); }
}
