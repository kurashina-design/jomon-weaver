package jp.kurashina.commons.helper;

import java.util.List;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.resource.Pagination;
import org.springframework.data.domain.Page;

public interface PaginationHelper<E, R> {
    Pagination<R> get(Page<E> page, String query, ResponseField fields, List<R> values);
}
