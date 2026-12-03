SOAP requests need HTTP Basic credentials of an AGENT or ADMIN account (header "Authorization: Basic base64(user:password)").
In SoapUI: Request > Auth (Basic) > Authorization type "Basic", enter the user and password, and tick "Pre-emptive".
Without credentials the service answers with a SOAP Fault whose PaymentFault code is UNAUTHORIZED.
Customer accounts get FORBIDDEN: customers use the mobile application (REST).
