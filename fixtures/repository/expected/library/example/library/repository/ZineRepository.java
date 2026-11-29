package example.library.repository;

import example.library.domain.Zine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface ZineRepository extends JpaRepository<Zine, Long> {

    /* {'identifier': True, 'searchable_fields': ['title', 'summary'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a.key FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Long> fetchPageOfKeys(Pageable pageable, String title, String summary);

    /* {'identifier': False, 'searchable_fields': ['title', 'summary'], 'entity_graph_collection': None, 'searchable_field_length': 2} */
    @Query("SELECT a FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Zine> fetchPage(Pageable pageable, String title, String summary);

}
