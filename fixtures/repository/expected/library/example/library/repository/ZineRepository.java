package example.library.repository;

import example.library.domain.Zine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface ZineRepository extends JpaRepository<Zine, Long> {

    /* {'identifier': True, 'searchable_fields': ['summary'], 'by_fields': ['issue'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a.key FROM Zine a WHERE (a.issue = :issue) AND (a.summary LIKE CONCAT('%', :summary, '%'))")
    Page<Long> fetchPageOfKeysByIssue(Pageable pageable, Integer issue, String summary);

    /* {'identifier': False, 'searchable_fields': ['summary'], 'by_fields': ['issue'], 'entity_graph_collection': None, 'searchable_field_length': 1} */
    @Query("SELECT a FROM Zine a WHERE (a.issue = :issue) AND (a.summary LIKE CONCAT('%', :summary, '%'))")
    Page<Zine> fetchPageByIssue(Pageable pageable, Integer issue, String summary);

    /* {'identifier': True, 'searchable_fields': ['title', 'summary'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a.key FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Long> fetchPageOfKeys(Pageable pageable, String title, String summary);

    /* {'identifier': True, 'searchable_fields': False, 'by_fields': ['issue'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a.key FROM Zine a WHERE a.issue = :issue")
    Page<Long> fetchPageOfKeysByIssue(Pageable pageable, Integer issue);

    /* {'identifier': True, 'searchable_fields': False, 'by_fields': ['issue', 'title'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a.key FROM Zine a WHERE a.issue = :issue AND a.title = :title")
    Page<Long> fetchPageOfKeysByIssueAndTitle(Pageable pageable, Integer issue, String title);

    /* {'identifier': True, 'searchable_fields': False, 'by_fields': ['title'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a.key FROM Zine a WHERE a.title = :title")
    Page<Long> fetchPageOfKeysByTitle(Pageable pageable, String title);

    /* {'identifier': False, 'searchable_fields': ['title', 'summary'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Zine> fetchPage(Pageable pageable, String title, String summary);

    /* {'identifier': False, 'searchable_fields': False, 'by_fields': ['issue'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Zine a WHERE a.issue = :issue")
    Page<Zine> fetchPageByIssue(Pageable pageable, Integer issue);

    /* {'identifier': False, 'searchable_fields': False, 'by_fields': ['issue', 'title'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Zine a WHERE a.issue = :issue AND a.title = :title")
    Page<Zine> fetchPageByIssueAndTitle(Pageable pageable, Integer issue, String title);

    /* {'identifier': False, 'searchable_fields': False, 'by_fields': ['title'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Zine a WHERE a.title = :title")
    Page<Zine> fetchPageByTitle(Pageable pageable, String title);

}
