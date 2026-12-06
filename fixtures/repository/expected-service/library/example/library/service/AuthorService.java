package example.library.service;

import example.library.domain.Author;
import example.library.resource.AuthorResponse;

import java.util.List;


public interface AuthorService {

    Author findWithBooksById(Long id);

    AuthorResponse findByName(String name, List<String> fieldList);

    Author findByName(String name);

}
