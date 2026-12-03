package jp.kurashina.commons.util;

import java.util.List;
import org.springframework.data.domain.Sort;

public final class SortUtils {
    private SortUtils() {}
    public static Sort getSort(List<String> fields) { return Sort.unsorted(); }
}
