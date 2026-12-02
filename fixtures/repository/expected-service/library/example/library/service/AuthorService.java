package example.library.service;

import example.library.domain.Author;
import example.library.resource.AuthorResponse;

import java.util.List;


public interface AuthorService {

    Author findWithBooksById(Long id);

    /* {'by_fields': ['name'], 'repository_instructions': {'FIND_BY': [], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.publisher', 'books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.publisher', 'books.author']}} */
    AuthorResponse findByName(String name, List<String> fieldList);

    /* {'by_fields': ['name'], 'repository_instructions': {'FIND_BY': [{'by_fields': ['name'], 'entity_graphs': True}, {'by_fields': ['name'], 'entity_graphs': False}], 'FIND_ALL': [], 'FIND_ALL_IN': [], 'PAGINATION': []}, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.publisher', 'books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.publisher', 'books.author']}} */
    Author findByName(String name);

}
