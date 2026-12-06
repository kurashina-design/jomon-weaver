package example.library.service;

import example.library.domain.Publisher;
import example.library.resource.PublisherResponse;

import java.util.List;
import java.util.Optional;


public interface PublisherService {

    PublisherResponse findByCountryAndName(String country, String name, List<String> fieldList);

    Publisher findByCountryAndName(String country, String name);

    PublisherResponse findByName(String name, List<String> fieldList);

    Publisher findByName(String name);

    PublisherResponse findById(Long id, List<String> fieldList);

    Publisher findById(Long id);

    Optional<Publisher> findByNameAndRetiredAtIsNull(String name);

    Publisher findByCountryNotAndRetiredAtIsNotNull(String country);

}
