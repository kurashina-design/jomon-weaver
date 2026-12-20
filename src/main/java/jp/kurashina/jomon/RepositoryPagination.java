package jp.kurashina.jomon;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import jp.kurashina.jomon.RepositoryGraphs.Graph;
import jp.kurashina.jomon.RepositoryQueries.OrderedMethods;
import jp.kurashina.jomon.RepositoryQueries.QueryMethod;

import static jp.kurashina.jomon.RepositoryQueries.globalSearchFields;
import static jp.kurashina.jomon.RepositoryQueries.instructions;
import static jp.kurashina.jomon.RepositoryQueries.optionalFields;
import static jp.kurashina.jomon.RepositoryQueries.plural;
import static jp.kurashina.jomon.RepositoryQueries.pythonBoolean;
import static jp.kurashina.jomon.RepositoryQueries.pythonList;
import static jp.kurashina.jomon.RepositoryQueries.readFields;
import static jp.kurashina.jomon.RepositoryQueries.readOptions;
import static jp.kurashina.jomon.RepositoryQueries.searchFields;
import static jp.kurashina.jomon.RepositoryQueries.searchPredicate;
import static jp.kurashina.jomon.RepositoryQueries.trueOption;
import static jp.kurashina.jomon.RepositoryQueries.upperFirst;
import static jp.kurashina.jomon.RepositoryQueries.validateOptions;
import static jp.kurashina.jomon.RepositoryQueries.whereClause;

final class RepositoryPagination {
    private RepositoryPagination() {
    }

    static List<QueryMethod> render(JsonNode metadata, String entity, String id, Map<String, String> fieldTypes,
                               List<Graph> graphs, Path path, OrderedMethods membership) {
        var direct = directPagination(metadata, entity, id, fieldTypes, path);
        if (!metadata.has("SERVICE_PAGINATION") && !metadata.has("SERVICE_PAGINATION_COMBINATIONS")) {
            return direct;
        }
        var derived = pagination(entity, id, fieldTypes, graphs, paginationRequests(metadata, fieldTypes, path),
                membership);
        var all = new java.util.LinkedHashMap<String, QueryMethod>();
        direct.forEach(method -> all.putIfAbsent(method.source(), method));
        derived.forEach(method -> all.putIfAbsent(method.source(), method));
        return List.copyOf(all.values());
    }

    private record PageFilter(List<String> equal, List<String> nulls, List<String> notNulls) {
        private static final PageFilter NONE = new PageFilter(List.of(), List.of(), List.of());

        boolean excludes(String field) {
            return equal.contains(field) || nulls.contains(field) || notNulls.contains(field);
        }
    }

    private record PaginationRequest(String key, PageFilter filter, List<String> search, List<String> derivedSearch,
                                     String reloadSearchComment) {
        List<String> reloadSearch(String id) {
            return derivedSearch.stream().filter(name -> !name.equals(id)).toList();
        }
    }

    private static List<PaginationRequest> paginationRequests(JsonNode metadata, Map<String, String> types, Path path) {
        var requests = new ArrayList<PaginationRequest>();
        for (JsonNode instruction : instructions(metadata, "SERVICE_PAGINATION", path)) {
            if (!instruction.isObject()) {
                throw new IllegalArgumentException("Expected a pagination instruction object: " + path);
            }
            instruction.fieldNames().forEachRemaining(key -> {
                if (!Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields").contains(key)) {
                    throw new UnsupportedOperationException("Unsupported pagination option " + key + ": " + path);
                }
            });
            var filter = pageFilter(instruction, types, path);
            JsonNode setting = instruction.path("searchable_fields");
            List<String> search = List.of();
            List<String> derived = List.of();
            String debugSearch = "None";
            if (setting.isBoolean()) {
                if (setting.booleanValue()) {
                    search = globalSearchFields(metadata, types, path);
                    derived = search.stream().filter(name -> !filter.equal().contains(name)).toList();
                    debugSearch = pythonList(derived);
                } else {
                    debugSearch = "False";
                }
            } else if (setting.isArray()) {
                var names = readFields(setting, types, path);
                search = names.stream().filter(name -> types.get(name).equals("String")).toList();
                derived = search;
                debugSearch = pythonList(names);
            } else if (!setting.isMissingNode() && !setting.isNull()) {
                throw new IllegalArgumentException("searchable_fields must be a boolean or field array: " + path);
            }
            rejectSearchNameClash(filter, search, path);
            requests.add(new PaginationRequest("SERVICE_PAGINATION", filter, search, derived, debugSearch));
        }
        for (JsonNode configuration : instructions(metadata, "SERVICE_PAGINATION_COMBINATIONS", path)) {
            var options = configuration.fieldNames();
            if (!configuration.isObject()) {
                throw new IllegalArgumentException("Expected a pagination combination object: " + path);
            }
            options.forEachRemaining(option -> {
                if (!Set.of("by_fields", "searchable_fields", "include_empty").contains(option)) {
                    throw new UnsupportedOperationException("Unsupported pagination combination option " + option + ": " + path);
                }
            });
            var fields = optionalFields(configuration, "by_fields", types, path);
            if (fields.isEmpty() || fields.size() > 8) {
                throw new IllegalArgumentException("Pagination combinations require 1 to 8 by_fields: " + path);
            }
            var settings = new LinkedHashSet<Boolean>();
            if (configuration.has("searchable_fields")) {
                var values = configuration.get("searchable_fields");
                if (!values.isArray() || values.isEmpty()) {
                    throw new IllegalArgumentException("Pagination combinations require a nonempty search boolean array: " + path);
                }
                for (JsonNode value : values) {
                    if (!value.isBoolean()) {
                        throw new IllegalArgumentException("Pagination combinations expect boolean search settings: " + path);
                    }
                    settings.add(value.booleanValue());
                }
            } else {
                settings.add(false);
                settings.add(true);
            }
            boolean includeEmpty = !configuration.has("include_empty")
                    || trueOption(configuration, "include_empty", path);
            for (int size = includeEmpty ? 0 : 1; size <= fields.size(); size++) {
                for (var combination : FieldCombinations.ofSize(fields, size)) {
                    var sorted = combination.stream().sorted().toList();
                    var filter = new PageFilter(sorted, List.of(), List.of());
                    for (boolean searches : settings) {
                        var search = searches ? globalSearchFields(metadata, types, path)
                                : List.<String>of();
                        var derived = search.stream().filter(name -> !sorted.contains(name)).toList();
                        rejectSearchNameClash(filter, search, path);
                        requests.add(new PaginationRequest("SERVICE_PAGINATION_COMBINATIONS", filter, search, derived,
                                searches ? pythonList(derived) : "False"));
                    }
                }
            }
        }
        return requests;
    }

    private static void rejectSearchNameClash(PageFilter filter, List<String> search, Path path) {
        if (filter.equal().contains(RepositoryQueries.SEARCH_PARAMETER)
                && search.stream().anyMatch(name -> !filter.excludes(name))) {
            throw RepositoryQueries.searchNameClash(path);
        }
    }

    private static PageFilter pageFilter(JsonNode instruction, Map<String, String> types, Path path) {
        return new PageFilter(optionalFields(instruction, "by_fields", types, path).stream().sorted().toList(),
                optionalFields(instruction, "is_nulls", types, path),
                optionalFields(instruction, "is_not_nulls", types, path));
    }

    private static List<QueryMethod> directPagination(JsonNode metadata, String entity, String id, Map<String, String> types,
                                                Path path) {
        var pages = new OrderedMethods();
        for (JsonNode instruction : instructions(metadata, "PAGINATION", path)) {
            var options = readOptions(instruction, path);
            validateOptions(options, Set.of("by_fields", "is_nulls", "is_not_nulls", "searchable_fields",
                    "identifier", "with_identifier", "entity_graphs"), List.of(), path);
            if (trueOption(instruction, "entity_graphs", path)) {
                continue;
            }
            var filter = pageFilter(instruction, types, path);
            var search = searchFields(instruction, metadata, types, path).stream()
                    .filter(name -> !filter.excludes(name)).toList();
            boolean identifier = trueOption(instruction, "identifier", path)
                    || trueOption(instruction, "with_identifier", path);
            rejectSearchNameClash(filter, search, path);
            page(pages, "PAGINATION", entity, id, types, search, identifier, filter);
        }
        return pages.inOrder();
    }

    private static Set<Integer> collidingArities(List<List<String>> fieldLists) {
        var namesAtArity = new HashMap<Integer, List<String>>();
        var collisions = new HashSet<Integer>();
        for (var fields : fieldLists) {
            List<String> first = namesAtArity.putIfAbsent(searchArity(fields), fields);
            if (first != null && !first.equals(fields)) {
                collisions.add(searchArity(fields));
            }
        }
        return collisions;
    }

    private static List<QueryMethod> pagination(String entity, String id, Map<String, String> types,
                                           List<Graph> graphs, List<PaginationRequest> requests, OrderedMethods reloads) {
        var pages = new OrderedMethods();
        var pageCollisions = collidingArities(requests.stream().map(PaginationRequest::derivedSearch).toList());
        var reloadCollisions = collidingArities(requests.stream().map(request -> request.reloadSearch(id)).toList());
        var variants = new ArrayList<Graph>();
        variants.add(null);
        variants.addAll(graphs);
        for (var request : requests) {
            var filter = request.filter();
            var filteredSearch = request.search().stream().filter(name -> !filter.excludes(name)).toList();
            page(pages, request.key(), entity, id, types, filteredSearch, true, filter);
            page(pages, request.key(), entity, id, types, filteredSearch, false, filter);
            if (graphs.isEmpty()) {
                continue;
            }
            if (filter.equal().isEmpty() || !pageCollisions.contains(searchArity(request.derivedSearch()))) {
                page(pages, request.key(), entity, id, types, request.derivedSearch(), true, PageFilter.NONE);
            }
            page(pages, request.key(), entity, id, types, List.of(), true, PageFilter.NONE);
            var search = request.reloadSearch(id);
            boolean collision = !filter.equal().isEmpty() && reloadCollisions.contains(searchArity(search));
            for (Graph variant : variants) {
                reload(reloads, request.key(), entity, id, types.get(id), collision ? List.of() : search,
                        collision ? "False" : request.reloadSearchComment(), variant);
            }
        }
        if (!graphs.isEmpty() && !requests.isEmpty()) {
            for (Graph variant : variants) {
                reload(reloads, requests.getFirst().key(), entity, id, types.get(id), List.of(), "False", variant);
            }
        }
        return pages.rendered();
    }

    private static void reload(OrderedMethods methods, String key, String entity, String id, String idType, List<String> search,
                                 String searchMetadata, Graph graph) {
        String ids = plural(id);
        String predicate = "a." + id + " IN :" + ids;
        if (!search.isEmpty()) {
            predicate = "(" + predicate + ") AND (" + searchPredicate(search) + ")";
        }
        String comment = "'in_field': '" + id + "', 'entity_graphs': " + pythonBoolean(graph != null)
                + ", 'searchable_fields': " + searchMetadata + ", 'sort': True"
                + ", 'entity_graph_collection': " + (graph == null ? "None" : graph.metadata())
                + ", 'searchable_field_length': " + search.size();
        String signature = "List<" + entity + "> findAll" + (graph == null ? "" : graph.withName())
                + "By" + upperFirst(id) + "In(Collection<" + idType + "> " + ids
                + searchArguments(search) + ", Sort sort);";
        methods.add(key, signature, comment, graph, "SELECT a FROM " + entity + " a WHERE " + predicate);
    }

    private static void page(OrderedMethods pages, String key, String entity, String id, Map<String, String> types,
                             List<String> search, boolean identifier, PageFilter filter) {
        var predicates = new ArrayList<String>();
        var parts = new StringBuilder();
        var arguments = new StringBuilder();
        if (!filter.equal().isEmpty()) {
            predicates.add(filter.equal().stream().map(name -> "a." + name + " = :" + name)
                    .collect(Collectors.joining(" AND ")));
            parts.append(filter.equal().stream().map(RepositoryQueries::upperFirst)
                    .collect(Collectors.joining("And")));
            filter.equal().forEach(name -> arguments.append(", ").append(types.get(name)).append(' ').append(name));
        }
        filter.nulls().forEach(name -> {
            predicates.add("a." + name + " IS NULL");
            parts.append(upperFirst(name)).append("IsNull");
        });
        filter.notNulls().forEach(name -> {
            predicates.add("a." + name + " IS NOT NULL");
            parts.append(upperFirst(name)).append("IsNotNull");
        });
        if (!search.isEmpty()) {
            predicates.add(searchPredicate(search));
        }
        String query = "SELECT a" + (identifier ? "." + id : "") + " FROM " + entity + " a" + whereClause(predicates);
        String signature = "Page<" + (identifier ? types.get(id) : entity) + "> fetchPage"
                + (identifier ? "Of" + upperFirst(plural(id)) : "")
                + (parts.isEmpty() ? "" : "By" + parts)
                + "(Pageable pageable" + arguments + searchArguments(search) + ");";
        String comment = "'identifier': " + pythonBoolean(identifier) + ", 'searchable_fields': "
                + searchMetadata(search) + fieldComment("by_fields", filter.equal())
                + fieldComment("is_nulls", filter.nulls()) + fieldComment("is_not_nulls", filter.notNulls())
                + ", 'entity_graph_collection': None, 'searchable_field_length': "
                + search.size();
        pages.add(key, signature, comment, null, query);
    }

    private static String fieldComment(String key, List<String> fields) {
        return fields.isEmpty() ? "" : ", '" + key + "': " + pythonList(fields);
    }

    private static String searchArguments(List<String> search) {
        return search.isEmpty() ? "" : ", String " + RepositoryQueries.SEARCH_PARAMETER;
    }

    /** Searched fields share one parameter, so any two non-empty searches have the same signature. */
    private static int searchArity(List<String> search) {
        return search.isEmpty() ? 0 : 1;
    }

    private static String searchMetadata(List<String> search) {
        return search.isEmpty() ? "False" : pythonList(search);
    }
}
