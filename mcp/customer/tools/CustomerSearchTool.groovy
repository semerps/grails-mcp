tool {
    name = "customer.search"
    title = "Customer Search"
    description = "Search customers"

    input {
        string "query", required: true, description: "Search text"
        integer "limit", required: false, defaultValue: 10
    }

    auth {
        roles = ["ROLE_USER"]
    }

    execute { ctx, args ->
        return [
            query: args.query,
            limit: args.limit ?: 10,
            user: ctx.user?.toString()
        ]
    }
}
