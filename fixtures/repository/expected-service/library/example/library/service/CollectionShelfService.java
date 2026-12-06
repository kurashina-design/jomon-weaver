package example.library.service;

import example.library.domain.CollectionShelf;
import example.library.resource.CollectionShelfResponse;
import example.library.support.Pagination;
import org.springframework.data.domain.Pageable;

import java.util.List;


public interface CollectionShelfService {

    CollectionShelfResponse findByLabel(String label, List<String> fieldList);

    CollectionShelf findByLabel(String label);

    Pagination<CollectionShelfResponse> pagination(Pageable pageable, String query, List<String> fieldList);

}
