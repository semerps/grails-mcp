mcp {
    name = "customer.orders"
    title = "Customer Orders MCP"
    description = "Customer order operations"

    auth {
        required = true
        roles = ["ROLE_ORDER_VIEW"]
    }
}
