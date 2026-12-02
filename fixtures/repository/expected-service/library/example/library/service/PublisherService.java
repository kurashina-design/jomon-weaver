package example.library.service;

import example.library.domain.Publisher;
import example.library.resource.PublisherResponse;

import java.util.List;
import java.util.Optional;


public interface PublisherService {

    /* {'by_fields': ['country', 'name'], 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    PublisherResponse findByCountryAndName(String country, String name, List<String> fieldList);

    /* {'by_fields': ['country', 'name'], 'repository_instructions': {'FIND_BY': [{'by_fields': ['country', 'name'], 'entity_graphs': True}, {'by_fields': ['country', 'name'], 'entity_graphs': False}], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    Publisher findByCountryAndName(String country, String name);

    /* {'by_fields': ['name'], 'is_nulls': ['retiredAt'], 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    PublisherResponse findByName(String name, List<String> fieldList);

    /* {'by_fields': ['name'], 'is_nulls': ['retiredAt'], 'repository_instructions': {'FIND_BY': [{'by_fields': ['name'], 'entity_graphs': True}, {'by_fields': ['name'], 'entity_graphs': False}], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    Publisher findByName(String name);

    /* {'by_fields': ['id'], 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    PublisherResponse findById(Long id, List<String> fieldList);

    /* {'by_fields': ['id'], 'repository_instructions': {'FIND_BY': [{'by_fields': ['id'], 'entity_graphs': True}, {'by_fields': ['id'], 'entity_graphs': False}], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': None} */
    Publisher findById(Long id);

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_fields': ['name'], 'is_nulls': ['retiredAt'], 'optional': True} */
    Optional<Publisher> findByNameAndRetiredAtIsNull(String name);

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_not_fields': ['country'], 'is_not_nulls': ['retiredAt']} */
    Publisher findByCountryNotAndRetiredAtIsNotNull(String country);

}
