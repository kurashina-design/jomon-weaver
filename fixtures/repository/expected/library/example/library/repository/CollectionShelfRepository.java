package example.library.repository;

import example.library.domain.CollectionShelf;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface CollectionShelfRepository extends JpaRepository<CollectionShelf, Long> {

    @Query("SELECT a FROM CollectionShelf a WHERE a.label = :label")
    CollectionShelf findByLabel(String label);

    @Query("SELECT a FROM CollectionShelf a WHERE a.aisle LIKE CONCAT('%', :aisle, '%') OR a.label LIKE CONCAT('%', :label, '%')")
    Page<CollectionShelf> fetchPage(Pageable pageable, String aisle, String label);

    @Query("SELECT a.id FROM CollectionShelf a WHERE a.aisle LIKE CONCAT('%', :aisle, '%') OR a.label LIKE CONCAT('%', :label, '%')")
    Page<Long> fetchPageOfIds(Pageable pageable, String aisle, String label);

}
