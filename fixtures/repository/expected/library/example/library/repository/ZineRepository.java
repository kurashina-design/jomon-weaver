package example.library.repository;

import example.library.domain.Zine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface ZineRepository extends JpaRepository<Zine, Long> {

    @Query("SELECT a.key FROM Zine a WHERE (a.issue = :issue) AND (a.summary LIKE CONCAT('%', :summary, '%'))")
    Page<Long> fetchPageOfKeysByIssue(Pageable pageable, Integer issue, String summary);

    @Query("SELECT a FROM Zine a WHERE (a.issue = :issue) AND (a.summary LIKE CONCAT('%', :summary, '%'))")
    Page<Zine> fetchPageByIssue(Pageable pageable, Integer issue, String summary);

    @Query("SELECT a.key FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Long> fetchPageOfKeys(Pageable pageable, String title, String summary);

    @Query("SELECT a.key FROM Zine a WHERE a.issue = :issue")
    Page<Long> fetchPageOfKeysByIssue(Pageable pageable, Integer issue);

    @Query("SELECT a.key FROM Zine a WHERE a.issue = :issue AND a.title = :title")
    Page<Long> fetchPageOfKeysByIssueAndTitle(Pageable pageable, Integer issue, String title);

    @Query("SELECT a.key FROM Zine a WHERE a.title = :title")
    Page<Long> fetchPageOfKeysByTitle(Pageable pageable, String title);

    @Query("SELECT a FROM Zine a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.summary LIKE CONCAT('%', :summary, '%')")
    Page<Zine> fetchPage(Pageable pageable, String title, String summary);

    @Query("SELECT a FROM Zine a WHERE a.issue = :issue")
    Page<Zine> fetchPageByIssue(Pageable pageable, Integer issue);

    @Query("SELECT a FROM Zine a WHERE a.issue = :issue AND a.title = :title")
    Page<Zine> fetchPageByIssueAndTitle(Pageable pageable, Integer issue, String title);

    @Query("SELECT a FROM Zine a WHERE a.title = :title")
    Page<Zine> fetchPageByTitle(Pageable pageable, String title);

}
