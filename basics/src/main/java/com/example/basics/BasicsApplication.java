package com.example.basics;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;

@ComponentScan
@Configuration
class CustomerServiceConfig {

    @Bean
    BPP bpp (){
        return new BPP();
    }

    static class BPP implements BeanPostProcessor {

        private final AtomicReference<TransactionTemplate> template = new AtomicReference<>();

        @Override
        public @Nullable Object postProcessAfterInitialization(@NonNull Object bean, @NonNull String beanName) throws BeansException {

            if (bean instanceof TransactionTemplate x) this.template.set(x);

            if (bean instanceof Tx tx) {
                return transactionProxy(this.template, tx, bean.getClass().getInterfaces());
            }
            return bean;
        }
    }


    @Bean
    DataSource dataSource() {
        var hikariDataSource = new HikariConfig();
        hikariDataSource.setJdbcUrl("jdbc:h2:mem:testdb");
        hikariDataSource.setUsername("sa");
        hikariDataSource.setPassword("");
        hikariDataSource.setMaximumPoolSize(10);
        return new HikariDataSource(hikariDataSource);
    }

    @Bean
    PlatformTransactionManager platformTransactionManager(DataSource ds) {
        return new JdbcTransactionManager(ds);
    }

    @Bean
    JdbcClient jdbcClient(DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }

    @Bean
    TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
//
//    @Bean
//    CustomerService customerService(TransactionTemplate template, JdbcClient jdbcClient) {
//        return new DefaultCustomerService(jdbcClient, template);
//    }

    private static <T> T transactionProxy(AtomicReference<TransactionTemplate> tt, T target, Class<?>[] clzz) {
        return (T) Proxy.newProxyInstance(tt.getClass().getClassLoader(), clzz,
                (_, method, args) -> tt.get().execute(_ -> {
                    try {
                        return method.invoke(target, args);
                    } catch (IllegalAccessException e) {
                        throw new RuntimeException(e);
                    } catch (InvocationTargetException e) {
                        throw new RuntimeException(e);
                    }
                }));
    }
}

public class BasicsApplication {

    public static void main(String[] args) {
        var applicationContext = new AnnotationConfigApplicationContext(CustomerServiceConfig.class);
        var realCustomerService = applicationContext.getBean(CustomerService.class);


        test(realCustomerService);
    }

    static void test(CustomerService customerService) {
        customerService.findAll().forEach(IO::println);
    }
}

// 1. dependency injection
// 2. portable service abstractions
// 3. aspected oriented programming
// 4. auto configuration


record Customer(int id, String name) {
}


interface Tx {
}

interface CustomerService {
    Collection<Customer> findAll();
}


@Service
class DefaultCustomerService implements Tx, CustomerService {

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    DefaultCustomerService(JdbcClient jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Override
    public Collection<Customer> findAll() {
        return jdbc
                .sql("select * from customers")
                .query((res, rowNum) -> new Customer(
                        res.getInt("id"), res.getString("name")))
                .list();
    }
}

//class TransactionalCustomerService implements CustomerService {
//
//    private final CustomerService target;
//    private final TransactionTemplate tt;
//
//    TransactionalCustomerService(TransactionTemplate tt, CustomerService target) {
//        this.target = target;
//        this.tt = tt;
//    }
//
//    @Override
//    public Collection<Customer> findAll() {
//        return tt.execute(_ -> target.findAll());
//    }
//}

//    private Collection<Customer> doInTx(DataSource dataSource) {
//        var customers = new ArrayList<Customer>();
//        try (var connection = dataSource.getConnection()) {
//            connection.setAutoCommit(false);
//            var statement = connection.prepareStatement("select * from customers");
//            var res = statement.executeQuery();
//            connection.commit();
//            while (res.next()) {
//                var id = res.getInt("id");
//                var name = res.getString("name");
//                var customer = new Customer(id, name);
//                customers.add(customer);
//            }
//        } catch (SQLException e) {
//            throw new RuntimeException(e);
//        }
//        return customers;
//    }


