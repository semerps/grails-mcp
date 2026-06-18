tool {
    name = "customer.orders.search"
    title = "Order Search"
    description = "Search orders for a customer"

    input {
        string "customerId", required: true
    }

    execute { ctx, args ->
        return [
            customerId: args.customerId,
            orders: []
        ]
    }
}
