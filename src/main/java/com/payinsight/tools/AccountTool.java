package com.payinsight.tools;

import com.payinsight.dao.AccountDao;
import com.payinsight.dao.CustomerDao;
import com.payinsight.model.Customer;
import com.payinsight.security.Account;
import com.payinsight.security.PasswordHasher;
import com.payinsight.security.PasswordPolicy;
import com.payinsight.security.Role;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

/**
 * Command-line management of login accounts (there is no default account: nothing can log in until you run this).
 *
 *   AccountTool demo                          creates "admin", "agent" and one account per existing customer, with
 *                                             RANDOM passwords shown once on screen
 *   AccountTool create <user> ADMIN|AGENT     asks for the password (not echoed)
 *   AccountTool create <user> CUSTOMER <customerId>
 *   AccountTool passwd <user>                 changes a password
 *   AccountTool list                          shows the accounts (never the hashes)
 *
 * In an IDE without a console, give the password in the environment variable PAYINSIGHT_NEW_PASSWORD.
 */
public class AccountTool {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public static void main(String[] args) {
        if (args.length == 0) {
            usage();
            return;
        }
        AccountDao accounts = new AccountDao();
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "demo":
                demo(accounts, new CustomerDao());
                break;
            case "create":
                create(accounts, new CustomerDao(), args);
                break;
            case "passwd":
                passwd(accounts, args);
                break;
            case "list":
                for (Account a : accounts.findAll()) {
                    System.out.printf("%-12s %-9s %-6s %s%n", a.getUsername(), a.getRole(), a.getCustomerId() == null ? "" : a.getCustomerId(), a.getDisplayName());
                }
                break;
            default:
                usage();
        }
    }

    private static void demo(AccountDao accounts, CustomerDao customers) {
        System.out.println("Creating demo accounts. The passwords are shown ONCE: copy them now into a password manager.\n");
        createWithRandomPassword(accounts, "admin", Role.ADMIN, null, "Administrator");
        createWithRandomPassword(accounts, "agent", Role.AGENT, null, "Channel agent");
        for (Customer c : customers.findAll()) {
            createWithRandomPassword(accounts, c.getId().toLowerCase(Locale.ROOT), Role.CUSTOMER, c.getId(), c.getName());
        }
        System.out.println("\nThese accounts are for demonstrations. Delete or re-create them before any real use.");
    }

    private static void createWithRandomPassword(AccountDao accounts, String username, Role role, String customerId, String displayName) {
        if (accounts.findByUsername(username).isPresent()) {
            System.out.printf("%-10s already exists, left unchanged%n", username);
            return;
        }
        char[] password = randomPassword();
        accounts.insert(new Account(username, PasswordHasher.hash(password), role, customerId, displayName));
        System.out.printf("%-10s %-9s password: %s%n", username, role, new String(password));
    }

    private static void create(AccountDao accounts, CustomerDao customers, String[] args) {
        if (args.length < 3) {
            usage();
            return;
        }
        String username = args[1];
        Role role = Role.valueOf(args[2].toUpperCase(Locale.ROOT));
        String customerId = null;
        String displayName = username;
        if (role == Role.CUSTOMER) {
            if (args.length < 4) {
                System.out.println("A CUSTOMER account needs a customer id: create <user> CUSTOMER C001");
                return;
            }
            customerId = args[3];
            Customer c = customers.findById(customerId).orElse(null);
            if (c == null) {
                System.out.println("Customer " + customerId + " does not exist.");
                return;
            }
            displayName = c.getName();
        }
        char[] password = askPassword(username);
        if (password == null) {
            return;
        }
        accounts.insert(new Account(username, PasswordHasher.hash(password), role, customerId, displayName));
        System.out.println("Account " + username + " (" + role + ") created.");
    }

    private static void passwd(AccountDao accounts, String[] args) {
        if (args.length < 2 || accounts.findByUsername(args[1]).isEmpty()) {
            System.out.println("Unknown account.");
            return;
        }
        char[] password = askPassword(args[1]);
        if (password != null) {
            accounts.updatePasswordHash(args[1], PasswordHasher.hash(password));
            System.out.println("Password of " + args[1] + " changed. Existing sessions stay valid until they expire.");
        }
    }

    private static char[] askPassword(String username) {
        char[] password;
        if (System.console() != null) {
            password = System.console().readPassword("New password for %s: ", username);
            char[] again = System.console().readPassword("Repeat the password: ");
            if (password == null || !java.util.Arrays.equals(password, again)) {
                System.out.println("The two entries differ.");
                return null;
            }
        } else if (System.getenv("PAYINSIGHT_NEW_PASSWORD") != null) {
            password = System.getenv("PAYINSIGHT_NEW_PASSWORD").toCharArray();
        } else {
            System.out.println("No console available: set PAYINSIGHT_NEW_PASSWORD.");
            return null;
        }
        List<String> problems = PasswordPolicy.check(username, password);
        if (!problems.isEmpty()) {
            problems.forEach(p -> System.out.println("- " + p));
            return null;
        }
        return password;
    }

    private static char[] randomPassword() {
        while (true) {
            char[] p = new char[16];
            for (int i = 0; i < p.length; i++) {
                p[i] = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
            }
            if (PasswordPolicy.check("", p).isEmpty()) {
                return p;
            }
        }
    }

    private static void usage() {
        System.out.println("Usage: AccountTool demo | create <user> ADMIN|AGENT | create <user> CUSTOMER <customerId> | passwd <user> | list");
    }
}
