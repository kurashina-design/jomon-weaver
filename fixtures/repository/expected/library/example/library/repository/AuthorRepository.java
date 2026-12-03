package example.library.repository;

import example.library.domain.Author;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;


@Repository
public interface AuthorRepository extends JpaRepository<Author, Long> {

    /* {'by_fields': ['name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Author a WHERE a.name = :name")
    Author findByName(String name);

    /* {'by_fields': ['id'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.publisher', 'books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.publisher', 'books.author']}} */
    @EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.id = :id")
    Author findWithBooksById(Long id);

    /* {'by_fields': ['name'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.publisher', 'books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.publisher', 'books.author']}} */
    @EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.name = :name")
    Author findWithBooksByName(String name);

    /* {'by_fields': ['penName'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.author']}} */
    @EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.penName = :penName")
    Author findWithBooksByPenName(String penName);

    /* {'by_fields': ['penName'], 'entity_graphs': ['books.publisher'], 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.publisher']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.publisher']}, 'searchable_field_length': 0} */
    @EntityGraph(attributePaths = { "books.publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.penName = :penName")
    List<Author> findAllWithBooksByPenName(String penName, Sort sort);

    /* {'in_field': 'penName', 'entity_graphs': ['books.author'], 'searchable_fields': ['name'], 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'List<Book>', 'camel_name': 'books', 'pascal_name': 'Books', 'label': 'Books', 'collection_class_name': 'List', 'collection_singular_class_name': 'Book', 'annotations': ['@OneToMany'], 'plural_camel_name': 'books', 'plural_pascal_name': 'Books', 'singular_camel_name': 'book', 'singular_pascal_name': 'Book', 'nested': ['books.author']}], 'screaming_dependencies': ['BOOKS'], 'dependencies_screaming_combinations': ['BOOKS'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithBooks'], 'instructions': ['books.author']}, 'searchable_field_length': 1} */
    @EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE (a.penName IN :penNames) AND (a.name LIKE CONCAT('%', :name, '%'))")
    List<Author> findAllWithBooksByPenNameIn(Collection<String> penNames, String name, Sort sort);

}
