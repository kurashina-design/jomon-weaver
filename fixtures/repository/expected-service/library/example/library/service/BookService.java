package example.library.service;

import example.library.domain.Book;
import example.library.resource.BookResponse;
import example.library.support.Pagination;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;


public interface BookService {

    BookResponse findByAuthorId(Long authorId, List<String> fieldList);

    Book findByAuthorId(Long authorId);

    List<BookResponse> findAllByAuthorId(Long authorId, String query, List<String> fieldList, List<String> sortList);

    List<BookResponse> findAllByAuthorIdIn(Collection<Long> authorIds, List<String> fieldList, List<String> sortList);

    Pagination<BookResponse> paginationByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String query, List<String> fieldList);

    Pagination<BookResponse> paginationByTitle(Pageable pageable, String title, String query, List<String> fieldList);

    Pagination<BookResponse> paginationByGenre(Pageable pageable, String genre, String query, List<String> fieldList);

}
