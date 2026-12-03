package com.payinsight.service.soap;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.dao.TransactionFilter;
import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.exception.ConflictException;
import com.payinsight.exception.NotFoundException;
import com.payinsight.exception.PayInsightException;
import com.payinsight.exception.TooManyAttemptsException;
import com.payinsight.exception.ValidationException;
import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.model.ValidationResult;
import com.payinsight.security.Security;

import jakarta.annotation.Resource;
import jakarta.jws.WebService;
import jakarta.xml.ws.WebServiceContext;
import jakarta.xml.ws.handler.MessageContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SOAP implementation (the "skeleton" side). It contains no business logic: every call
 *   1. checks the caller's HTTP Basic credentials (AGENT or ADMIN account),
 *   2. delegates to {@link PaymentBusinessService},
 *   3. converts exceptions into SOAP Faults (UNAUTHORIZED, FORBIDDEN, VALIDATION_FAILED, NOT_FOUND, CONFLICT...).
 */
@WebService(
        endpointInterface = "com.payinsight.service.soap.IPaymentService",
        targetNamespace = SoapNamespaces.NAMESPACE,
        serviceName = SoapNamespaces.SERVICE_NAME,
        portName = SoapNamespaces.PORT_NAME)
public class PaymentService implements IPaymentService {

    private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());

    private final PaymentBusinessService business = new PaymentBusinessService();

    @Resource
    private WebServiceContext context;

    /** Authenticates the call, runs the action, translates failures into SOAP Faults. */
    private <T> T run(Supplier<T> action) throws PaymentFault {
        try {
            @SuppressWarnings("unchecked")
            Map<String, List<String>> headers = (Map<String, List<String>>) context.getMessageContext().get(MessageContext.HTTP_REQUEST_HEADERS);
            SoapAuthenticator.authenticate(Security.authService(), headers);
            return action.get();
        } catch (PayInsightException e) {
            throw toFault(e);
        }
    }

    @Override
    public Transaction getTransaction(String transactionId) throws PaymentFault {
        return run(() -> business.getTransaction(transactionId));
    }

    @Override
    public List<Transaction> getTransactionsByChannel(String channel) throws PaymentFault {
        return run(() -> business.listTransactions(new TransactionFilter().channel(channel)));
    }

    @Override
    public List<Transaction> getApprovedTransactions() throws PaymentFault {
        return run(() -> business.listTransactions(new TransactionFilter().status("approved")));
    }

    @Override
    public List<Transaction> getTransactionsAboveAmount(BigDecimal minimumAmount) throws PaymentFault {
        return run(() -> {
            if (minimumAmount == null) {
                throw new ValidationException("minimumAmount is required.");
            }
            return business.listTransactions(new TransactionFilter().minAmount(minimumAmount));
        });
    }

    @Override
    public int getTransactionCount() throws PaymentFault {
        return run(business::countTransactions);
    }

    @Override
    public ValidationResult validateTransaction(Transaction transaction) throws PaymentFault {
        return run(() -> business.validateTransaction(transaction));
    }

    @Override
    public Transaction registerTransaction(Transaction transaction) throws PaymentFault {
        return run(() -> business.createTransaction(transaction));
    }

    @Override
    public List<ChannelStatistics> getChannelStatistics() throws PaymentFault {
        return run(business::channelStatistics);
    }

    @Override
    public List<Customer> getCustomers() throws PaymentFault {
        return run(business::listCustomers);
    }

    @Override
    public List<Merchant> getMerchants() throws PaymentFault {
        return run(business::listMerchants);
    }

    @Override
    public List<Terminal> getTerminals() throws PaymentFault {
        return run(business::listTerminals);
    }

    @Override
    public List<ErrorCode> getErrorCodes() throws PaymentFault {
        return run(business::listErrorCodes);
    }

    /** Converts an application exception into a SOAP Fault with a code and details. */
    static PaymentFault toFault(PayInsightException e) {
        if (e instanceof ValidationException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("VALIDATION_FAILED", ((ValidationException) e).getErrors()));
        }
        if (e instanceof NotFoundException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("NOT_FOUND", List.of(e.getMessage())));
        }
        if (e instanceof ConflictException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("CONFLICT", List.of(e.getMessage())));
        }
        if (e instanceof AuthenticationException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("UNAUTHORIZED", List.of(e.getMessage())));
        }
        if (e instanceof AccessDeniedException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("FORBIDDEN", List.of(e.getMessage())));
        }
        if (e instanceof TooManyAttemptsException) {
            return new PaymentFault(e.getMessage(), new PaymentFaultInfo("TOO_MANY_ATTEMPTS", List.of(e.getMessage())));
        }
        // Unexpected failure: log the details on the server, send a neutral message to the client.
        LOGGER.log(Level.SEVERE, "Unexpected error in SOAP service", e);
        return new PaymentFault("The service could not complete the request.",
                new PaymentFaultInfo("INTERNAL_ERROR", List.of("Please try again later.")));
    }
}
