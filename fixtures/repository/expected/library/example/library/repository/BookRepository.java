package example.library.repository;

import example.library.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;


@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    /* {'by_fields': ['authorId'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findByAuthorId(Long authorId);

    /* {'by_fields': ['authorId'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}} */
    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithAuthorByAuthorId(Long authorId);

    /* {'by_fields': ['authorId'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}} */
    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithAuthorPublisherByAuthorId(Long authorId);

    /* {'by_fields': ['authorId'], 'entity_graphs': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}} */
    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithPublisherByAuthorId(Long authorId);

    /* {'in_field': 'id', 'entity_graphs': False, 'searchable_fields': False, 'sort': True, 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllByIdIn(Collection<Long> ids, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': False, 'searchable_fields': ['title', 'genre'], 'sort': True, 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': False, 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 0} */
    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithAuthorByIdIn(Collection<Long> ids, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': ['title', 'genre'], 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 2} */
    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': False, 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 0} */
    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithAuthorPublisherByIdIn(Collection<Long> ids, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': ['title', 'genre'], 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 2} */
    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorPublisherByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': False, 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 0} */
    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithPublisherByIdIn(Collection<Long> ids, Sort sort);

    /* {'in_field': 'id', 'entity_graphs': True, 'searchable_fields': ['title', 'genre'], 'sort': True, 'entity_graph_collection': {'entity_graph_schemas': [{'class_name': 'Publisher', 'camel_name': 'publisher', 'pascal_name': 'Publisher', 'label': 'Publisher', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'publisher', 'plural_pascal_name': 'Publisher', 'singular_camel_name': 'publishe', 'singular_pascal_name': 'Publishe'}, {'class_name': 'Author', 'camel_name': 'author', 'pascal_name': 'Author', 'label': 'Author', 'collection_class_name': '', 'collection_singular_class_name': '', 'annotations': ['@ManyToOne'], 'plural_camel_name': 'author', 'plural_pascal_name': 'Author', 'singular_camel_name': 'autho', 'singular_pascal_name': 'Autho'}], 'screaming_dependencies': ['PUBLISHER', 'AUTHOR'], 'dependencies_screaming_combinations': ['AUTHOR,PUBLISHER', 'AUTHOR', 'PUBLISHER'], 'entity_graph_annotations': ['@EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)', '@EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)'], 'with_dependencies': ['WithAuthorPublisher', 'WithAuthor', 'WithPublisher'], 'instructions': ['publisher', 'author']}, 'searchable_field_length': 2} */
    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithPublisherByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    /* {'identifier': False, 'searchable_fields': ['title', 'genre'], 'by_fields': ['authorId'], 'is_not_nulls': ['publishedAt'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.publishedAt IS NOT NULL) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Book> fetchPageByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String title, String genre);

    /* {'identifier': False, 'searchable_fields': ['title'], 'by_fields': ['genre'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a FROM Book a WHERE (a.genre = :genre) AND (a.title LIKE CONCAT('%', :title, '%'))")
    Page<Book> fetchPageByGenre(Pageable pageable, String genre, String title);

    /* {'identifier': False, 'searchable_fields': ['genre'], 'by_fields': ['title'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a FROM Book a WHERE (a.title = :title) AND (a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Book> fetchPageByTitle(Pageable pageable, String title, String genre);

    /* {'identifier': True, 'searchable_fields': False, 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a.id FROM Book a")
    Page<Long> fetchPageOfIds(Pageable pageable);

    /* {'identifier': True, 'searchable_fields': ['title', 'genre'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a.id FROM Book a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%')")
    Page<Long> fetchPageOfIds(Pageable pageable, String title, String genre);

    /* {'identifier': True, 'searchable_fields': ['title', 'genre'], 'by_fields': ['authorId'], 'is_not_nulls': ['publishedAt'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a.id FROM Book a WHERE (a.authorId = :authorId) AND (a.publishedAt IS NOT NULL) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Long> fetchPageOfIdsByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String title, String genre);

    /* {'identifier': True, 'searchable_fields': ['title'], 'by_fields': ['genre'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a.id FROM Book a WHERE (a.genre = :genre) AND (a.title LIKE CONCAT('%', :title, '%'))")
    Page<Long> fetchPageOfIdsByGenre(Pageable pageable, String genre, String title);

    /* {'identifier': True, 'searchable_fields': ['genre'], 'by_fields': ['title'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a.id FROM Book a WHERE (a.title = :title) AND (a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Long> fetchPageOfIdsByTitle(Pageable pageable, String title, String genre);

}
