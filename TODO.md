# --== V1 Release roadmap ==--

Priority:

* shop tests
* shop repo
* flash messages
* admin:
    * view users
    * view orders
    * update order status
    * add plant
* stock
* invitation
* real repo
    * migrations
* i18n

Roadmap:

* Functionality:
    * Shop:
        * Cancel order
        * Stock!
        * Create order when click on checkout
            * Update order status to confirmed when order is confirmed
            * This avoid price change issues
    * Admin:
        * Add product
            * Based on plants(?)
        * Manage orders
            * List
            * Update status
                * In packaging/delivery
                * Delivered
        * View users
    * User
        * Invitations
        * Additional info field for address

* UX:
    * i18n
    * Finish template work
    * Nice error messages on login/signup form
    * Hamburger menu fix
    * Flash error messages globally
    * Use the proper cart template
    * Opening page
        * Recommend products
        * Blog post about shop
    * Footer

* Tech debt:
    * Code todos
    * No shop service tests
    * Real repo
        * Migration(?)
        * TX

* Infrastructure:
    * CI on github actions
        * Werror
        * test
        * package
    * Deploy
        * Hosting
        * Domain
        * Semiautomated deploy
            * manual trigger, automatic process

# --== V2 ideas ==--

* htmx ui for:
    * add remove products to cart
    * change password
    * change address
* Favorite products
* Subscribe to newsletter
* Promotions
* Recommended pairs
* Content
    * About us
    * Pictures
    * Blog