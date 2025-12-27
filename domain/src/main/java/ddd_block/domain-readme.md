
1. creating entity and using hibernate annotations
@ManyToOne , @Id, @Embeded

2. value objects

3. using interfaces inside domain entities as strategies  but application layer should manage or inject the right implementation 


Strategies:

Layer: Domain/Application layer
Purpose: Encapsulate business algorithms and rules
When: Different ways to calculate, validate, or process domain concepts
Returned by: Application services based on business policies
Example: Pricing calculations, tax rules, shipping methods

Converters:

Layer: Infrastructure layer (JPA/persistence)
Purpose: Translate between domain representations and database columns
When: Persisting value objects, custom types, or complex structures
Automatic: Applied transparently by ORM framework
Example: Money → String, Publisher → JSON, CustomerId → Long