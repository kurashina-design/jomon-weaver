package example.library.service;

import example.library.domain.CollectionShelf;
import example.library.resource.CollectionShelfResponse;
import jp.kurashina.commons.resource.Pagination;
import org.springframework.data.domain.Pageable;

import java.util.List;


public interface CollectionShelfService {

    /* {'by_fields': ['label'], 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    CollectionShelfResponse findByLabel(String label, List<String> fieldList);

    /* {'by_fields': ['label'], 'repository_instructions': {'FIND_BY': [{'by_fields': ['label'], 'entity_graphs': True}, {'by_fields': ['label'], 'entity_graphs': False}], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    CollectionShelf findByLabel(String label);

    /* {'searchable_fields': True, 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None, 'searchable_field_length': 2} */
    Pagination<CollectionShelfResponse> pagination(Pageable pageable, String query, List<String> fieldList);

}
