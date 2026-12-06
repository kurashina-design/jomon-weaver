package example.library.service;

import example.library.domain.Author;
import example.library.repository.AuthorRepository;
import example.library.resource.AuthorResponse;
import example.library.support.CollectionUtils;
import example.library.support.PaginationHelper;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static example.library.domain.Author_.*;


@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class AuthorServiceImpl implements AuthorService {

    private final AuthorRepository authorRepository;
    private final PaginationHelper<Author, AuthorResponse> paginationHelper = new PaginationHelper<>();

    @Override
    @Transactional(readOnly = true)
    public Author findWithBooksById(Long id){
        return authorRepository.findWithBooksById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Author findByName(String name) {
        return authorRepository.findByName(name);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthorResponse findByName(String name, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Author author;
        if (ResponseFieldUtils.isNotEmpty(responseField)) {
            if (responseField.containsAll(BOOKS)) {
                author = authorRepository.findWithBooksByName(name);
            } else {
                author = authorRepository.findByName(name);
            }
        } else {
            author = authorRepository.findByName(name);
        }
        if (author != null) {
            return new AuthorResponse(author, responseField);
        }
        return null;
    }

    private List<AuthorResponse> getAuthorResponseList(Collection<Author> authorCollection, ResponseField responseField) {
        List<AuthorResponse> authorResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(authorCollection)) {
            authorCollection.forEach(author -> authorResponseList.add(new AuthorResponse(author, responseField)));
        }
        return authorResponseList;
    }

}
