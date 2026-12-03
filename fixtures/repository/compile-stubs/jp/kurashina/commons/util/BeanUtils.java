package jp.kurashina.commons.util;

import java.util.Collection;
import java.util.Set;

public final class BeanUtils {
    private BeanUtils() {}
    public static void copyProperties(Object source, Object target, Set<String> ignored) {}
    public static void copySpecificProperties(Object source, Object target, Collection<String> fields,
                                              Set<String> ignored) {}
}
