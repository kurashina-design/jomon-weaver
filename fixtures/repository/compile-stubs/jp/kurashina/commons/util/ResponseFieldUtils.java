package jp.kurashina.commons.util;

import jp.kurashina.commons.dto.ResponseField;
import java.util.List;

public final class ResponseFieldUtils {
    private ResponseFieldUtils() {}
    public static boolean isEmpty(ResponseField field) { return true; }
    public static boolean isNotEmpty(ResponseField field) { return false; }
    public static ResponseField build(List<String> fields) { return null; }
}
