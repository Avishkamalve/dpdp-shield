## API
- POST /consent?userId=u1&granted=true : record or withdraw consent
- GET /consent?userId=u1 : consent history
- POST /redact?userId=u1 : mask text
- POST /chat?userId=u1 : mask text, then send it to a model
- DELETE /users/u1 : erase a user's records

## Results (synthetic test set, 300 messages)
98.3% recall on Aadhaar, PAN and UPI; 98.8% overall

## Limitations
No login. Test messages are computer-generated, so real text will likely score lower.
Does not detect names or addresses. A learning project, not proof of DPDP compliance.
