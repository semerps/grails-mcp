resource {
    uri = "customer://profile/{id}"
    title = "Customer Profile"
    description = "Returns a customer profile"

    auth {
        roles = ["ROLE_USER"]
    }

    read { ctx, params ->
        return [
            id: params.id,
            type: "customer-profile"
        ]
    }
}
