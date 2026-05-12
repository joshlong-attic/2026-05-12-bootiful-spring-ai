package com.example.boot;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;


@SpringBootApplication
public class BasicsApplication {

    public static void main(String[] args) {
        SpringApplication.run(BasicsApplication.class, args);
    }

    @Bean
    ApplicationRunner runner(CustomerService customerService) {
        return _ -> customerService.findAll().forEach(IO::println);
    }
}

record Customer(int id, String name) {
}

interface CustomerRepository extends ListCrudRepository<Customer, Integer> {
}

@Service
@Transactional
class CustomerService {

    private final CustomerRepository repository;

    CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    public Collection<Customer> findAll() {
        return repository.findAll();
    }
}
