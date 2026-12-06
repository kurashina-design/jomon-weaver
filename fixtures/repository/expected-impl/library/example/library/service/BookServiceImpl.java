package example.library.service;

import example.library.domain.Book;
import example.library.repository.BookRepository;
import example.library.resource.BookResponse;
import example.library.support.CollectionUtils;
import example.library.support.Pagination;
import example.library.support.PaginationHelper;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import example.library.support.SortUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static example.library.domain.Book_.*;


@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
    private final PaginationHelper<Book, BookResponse> paginationHelper = new PaginationHelper<>();

    @Override
    @Transactional(readOnly = true)
    public Book findByAuthorId(Long authorId) {
        return bookRepository.findByAuthorId(authorId);
    }

    @Override
    @Transactional(readOnly = true)
    public BookResponse findByAuthorId(Long authorId, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Book book;
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(AUTHOR,PUBLISHER)) {
                book = bookRepository.findWithAuthorPublisherByAuthorId(authorId);
            } else if (responseField.containsAll(AUTHOR)) {
                book = bookRepository.findWithAuthorByAuthorId(authorId);
            } else if (responseField.containsAll(PUBLISHER)) {
                book = bookRepository.findWithPublisherByAuthorId(authorId);
            } else {
                book = bookRepository.findByAuthorId(authorId);
            }
        } else {
            book = bookRepository.findByAuthorId(authorId);
        }
        if (book != null) {
            return new BookResponse(book, responseField);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookResponse> findAllByAuthorId(Long authorId, String query, List<String> fieldList, List<String> sortList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Sort sort = SortUtils.getSort(sortList);
        List<Book> bookList = null;
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(AUTHOR,PUBLISHER)) {
                bookList = bookRepository.findAllWithAuthorPublisherByAuthorId(authorId, query, query, sort);
            } else if (responseField.containsAll(AUTHOR)) {
                bookList = bookRepository.findAllWithAuthorByAuthorId(authorId, query, query, sort);
            } else if (responseField.containsAll(PUBLISHER)) {
                bookList = bookRepository.findAllWithPublisherByAuthorId(authorId, query, query, sort);
            } else {
                bookList = bookRepository.findAllByAuthorId(authorId, query, query, sort);
            }
        } else {
            bookList = bookRepository.findAllByAuthorId(authorId, query, query, sort);
        }
        return getBookResponseList(bookList, responseField);
    }

    public List<BookResponse> findAllByAuthorIdIn(Collection<Long> authorIds, List<String> fieldList, List<String> sortList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Sort sort = SortUtils.getSort(sortList);
        List<Book> bookList;
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(AUTHOR,PUBLISHER)) {
                bookList = bookRepository.findAllWithAuthorPublisherByAuthorIdIn(authorIds, sort);
            } else if (responseField.containsAll(AUTHOR)) {
                bookList = bookRepository.findAllWithAuthorByAuthorIdIn(authorIds, sort);
            } else if (responseField.containsAll(PUBLISHER)) {
                bookList = bookRepository.findAllWithPublisherByAuthorIdIn(authorIds, sort);
            } else {
                bookList = bookRepository.findAllByAuthorIdIn(authorIds, sort);
            }
        } else {
            bookList = bookRepository.findAllByAuthorIdIn(authorIds, sort);
        }
        return getBookResponseList(bookList, responseField);
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<BookResponse> paginationByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String query, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        List<Book> bookList;
        Sort sort = pageable.getSort();
        Page<Long> pageOfIds = bookRepository.fetchPageOfIdsByAuthorIdPublishedAtIsNotNull(pageable, authorId, query, query);
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(PUBLISHER)) {
                bookList = bookRepository.findAllWithAuthorPublisherByIdIn(pageOfIds.getContent(), sort);
            } else if (responseField.containsAll(AUTHOR)) {
                bookList = bookRepository.findAllWithAuthorByIdIn(pageOfIds.getContent(), sort);
            } else {
                bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
            }
        } else {
            bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
        }
        Page<Book> page = new PageImpl<>(bookList, pageable, pageOfIds.getTotalElements());
        return paginationHelper.get(page, query, responseField, getBookResponseList(bookList, responseField));
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<BookResponse> paginationByTitle(Pageable pageable, String title, String query, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        List<Book> bookList;
        Sort sort = pageable.getSort();
        Page<Long> pageOfIds = bookRepository.fetchPageOfIdsByTitle(pageable, title, query);
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(PUBLISHER)) {
                bookList = bookRepository.findAllWithAuthorPublisherByIdIn(pageOfIds.getContent(), sort);
            } else if (responseField.containsAll(AUTHOR)) {
                bookList = bookRepository.findAllWithAuthorByIdIn(pageOfIds.getContent(), sort);
            } else {
                bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
            }
        } else {
            bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
        }
        Page<Book> page = new PageImpl<>(bookList, pageable, pageOfIds.getTotalElements());
        return paginationHelper.get(page, query, responseField, getBookResponseList(bookList, responseField));
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<BookResponse> paginationByGenre(Pageable pageable, String genre, String query, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        List<Book> bookList;
        Sort sort = pageable.getSort();
        Page<Long> pageOfIds = bookRepository.fetchPageOfIdsByGenre(pageable, genre, query);
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(PUBLISHER)) {
                bookList = bookRepository.findAllWithAuthorPublisherByIdIn(pageOfIds.getContent(), sort);
            } else if (responseField.containsAll(AUTHOR)) {
                bookList = bookRepository.findAllWithAuthorByIdIn(pageOfIds.getContent(), sort);
            } else {
                bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
            }
        } else {
            bookList = bookRepository.findAllByIdIn(pageOfIds.getContent(), sort);
        }
        Page<Book> page = new PageImpl<>(bookList, pageable, pageOfIds.getTotalElements());
        return paginationHelper.get(page, query, responseField, getBookResponseList(bookList, responseField));
    }

    private List<BookResponse> getBookResponseList(Collection<Book> bookCollection, ResponseField responseField) {
        List<BookResponse> bookResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(bookCollection)) {
            bookCollection.forEach(book -> bookResponseList.add(new BookResponse(book, responseField)));
        }
        return bookResponseList;
    }

}
