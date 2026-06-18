prompt {
    name = "customer.summary"
    title = "Customer Summary"
    description = "Builds a customer summary prompt"

    arguments {
        string "customerId", required: true
    }

    render { ctx, args ->
        return "Summarize customer ${args.customerId} for ${ctx.user ?: 'anonymous'}."
    }
}
