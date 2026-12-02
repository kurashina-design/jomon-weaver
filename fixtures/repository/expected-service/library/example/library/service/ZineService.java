package example.library.service;

import example.library.resource.ZineResponse;
import jp.kurashina.commons.resource.Pagination;
import org.springframework.data.domain.Pageable;

import java.util.List;


public interface ZineService {

    /* {'searchable_fields': True, 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None, 'searchable_field_length': 2} */
    Pagination<ZineResponse> pagination(Pageable pageable, String query, List<String> fieldList);

    /* {'by_fields': ['title'], 'searchable_fields': False, 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None, 'searchable_field_length': 0} */
    Pagination<ZineResponse> paginationByTitle(Pageable pageable, String title, List<String> fieldList);

    /* {'by_fields': ['issue'], 'searchable_fields': False, 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None, 'searchable_field_length': 0} */
    Pagination<ZineResponse> paginationByIssue(Pageable pageable, Integer issue, List<String> fieldList);

    /* {'by_fields': ['issue', 'title'], 'searchable_fields': False, 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None, 'searchable_field_length': 0} */
    Pagination<ZineResponse> paginationByIssueAndTitle(Pageable pageable, Integer issue, String title, List<String> fieldList);

}
