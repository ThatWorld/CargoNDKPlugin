use std::env;

fn main() {
    for ele in env::vars() {
        println!("cargo:warning={}={}", ele.0, ele.1);
    }
}
