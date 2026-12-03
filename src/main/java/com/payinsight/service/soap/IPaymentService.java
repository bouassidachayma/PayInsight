package com.payinsight.service.soap;

import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.model.ValidationResult;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;

import java.math.BigDecimal;
import java.util.List;

/**
 * SOAP contract of PayInsight (the WSDL is generated from this interface).
 * Every operation can raise a {@link PaymentFault} (SOAP Fault) on invalid input or missing data.
 */
@WebService(name = "PaymentPortType", targetNamespace = SoapNamespaces.NAMESPACE)
public interface IPaymentService {

    /** Returns one transaction. Fault NOT_FOUND when the ID is unknown. */
    @WebMethod
    @WebResult(name = "transaction")
    Transaction getTransaction(@WebParam(name = "transactionId") String transactionId) throws PaymentFault;

    /** Returns the transactions of one channel (ONLINE, MOBILE, ATM or POS). */
    @WebMethod
    @WebResult(name = "transaction")
    List<Transaction> getTransactionsByChannel(@WebParam(name = "channel") String channel) throws PaymentFault;

    @WebMethod
    @WebResult(name = "transaction")
    List<Transaction> getApprovedTransactions() throws PaymentFault;

    /** Returns the transactions whose amount is strictly greater than the given value. */
    @WebMethod
    @WebResult(name = "transaction")
    List<Transaction> getTransactionsAboveAmount(@WebParam(name = "minimumAmount") BigDecimal minimumAmount) throws PaymentFault;

    @WebMethod
    @WebResult(name = "count")
    int getTransactionCount() throws PaymentFault;

    /** Checks a transaction against every business rule without saving it. Never raises a fault for rule violations. */
    @WebMethod
    @WebResult(name = "validationResult")
    ValidationResult validateTransaction(@WebParam(name = "transaction") Transaction transaction) throws PaymentFault;

    /**
     * Records a transaction. The id may be left empty: the server then assigns the next free one.
     * Fault VALIDATION_FAILED (with details) or CONFLICT (duplicate ID) when refused.
     */
    @WebMethod
    @WebResult(name = "transaction")
    Transaction registerTransaction(@WebParam(name = "transaction") Transaction transaction) throws PaymentFault;

    /** Monitoring figures for the four payment channels. */
    @WebMethod
    @WebResult(name = "channelStatistics")
    List<ChannelStatistics> getChannelStatistics() throws PaymentFault;

    // ---- reference data, so that a remote node needs nothing but this contract ----

    @WebMethod
    @WebResult(name = "customer")
    List<Customer> getCustomers() throws PaymentFault;

    @WebMethod
    @WebResult(name = "merchant")
    List<Merchant> getMerchants() throws PaymentFault;

    @WebMethod
    @WebResult(name = "terminal")
    List<Terminal> getTerminals() throws PaymentFault;

    @WebMethod
    @WebResult(name = "errorCode")
    List<ErrorCode> getErrorCodes() throws PaymentFault;
}
