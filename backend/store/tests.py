from django.test import SimpleTestCase


class PublicRouteTests(SimpleTestCase):
    def test_login_page(self):
        response = self.client.get("/login")
        self.assertEqual(response.status_code, 200)

    def test_register_page(self):
        response = self.client.get("/register")
        self.assertEqual(response.status_code, 200)

